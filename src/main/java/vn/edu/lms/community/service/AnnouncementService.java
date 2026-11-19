package vn.edu.lms.community.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.community.client.CourseClient;
import vn.edu.lms.community.client.dto.CourseInternalResponse;
import vn.edu.lms.community.client.dto.CourseStatusResponse;
import vn.edu.lms.community.domain.entity.Announcement;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.domain.enums.OutboxStatus;
import vn.edu.lms.community.dto.request.CreateAnnouncementRequest;
import vn.edu.lms.community.dto.request.UpdateAnnouncementRequest;
import vn.edu.lms.community.dto.response.AnnouncementResponse;
import vn.edu.lms.community.exception.CommunityErrorCode;
import vn.edu.lms.community.exception.CourseNotPublishedException;
import vn.edu.lms.community.exception.ForbiddenOperationException;
import vn.edu.lms.community.exception.ResourceNotFoundException;
import vn.edu.lms.community.exception.ServiceUnavailableException;
import vn.edu.lms.community.mapper.AnnouncementMapper;
import vn.edu.lms.community.repository.AnnouncementRepository;
import vn.edu.lms.community.repository.OutboxEventRepository;
import vn.edu.lms.community.util.SecurityUtils;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AnnouncementService {

    AnnouncementRepository announcementRepository;
    AnnouncementMapper announcementMapper;
    CourseClient courseClient;
    OutboxEventRepository outboxEventRepository;
    ObjectMapper objectMapper;

    @Transactional
    public AnnouncementResponse createAnnouncement(UUID courseId, UUID instructorId, String rolesHeader, CreateAnnouncementRequest request) {
        // 1. Role pre-check: must be instructor or admin
        SecurityUtils.checkInstructorOrAdmin(rolesHeader);

        // 2. Fetch course information from CourseClient
        CourseInternalResponse course = getCourseOrThrow(courseId);

        // 3. Invariant: course must be published
        if (!"PUBLISHED".equalsIgnoreCase(course.status())) {
            throw new CourseNotPublishedException(courseId, course.status());
        }

        // 4. Role check: must be course instructor or admin
        boolean isAdmin = SecurityUtils.isAdmin(rolesHeader);
        if (!isAdmin && (course.instructorId() == null || !course.instructorId().equals(instructorId))) {
            throw new ForbiddenOperationException("Access denied: only course instructor or admin may post announcements for course " + courseId);
        }

        // 5. Persist announcement
        Announcement announcement = Announcement.builder()
                .courseId(courseId)
                .instructorId(instructorId)
                .title(request.title())
                .content(request.content())
                .isEdited(false)
                .isDeleted(false)
                .build();
        Announcement saved = announcementRepository.save(announcement);

        // 6. Emit ANNOUNCEMENT_POSTED outbox event
        publishAnnouncementOutboxEvent(saved);

        return announcementMapper.toAnnouncementResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<AnnouncementResponse> getAnnouncements(UUID courseId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Announcement> announcements = announcementRepository
                .findByCourseIdAndIsDeletedFalseOrderByCreatedAtDesc(courseId, pageable);
        return announcements.map(announcementMapper::toAnnouncementResponse);
    }

    @Transactional(readOnly = true)
    public AnnouncementResponse getAnnouncementById(UUID courseId, UUID id) {
        Announcement announcement = announcementRepository.findByIdAndCourseIdAndIsDeletedFalse(id, courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Announcement", id));
        return announcementMapper.toAnnouncementResponse(announcement);
    }

    @Transactional
    public AnnouncementResponse updateAnnouncement(UUID courseId, UUID id, UUID userId, String rolesHeader, UpdateAnnouncementRequest request) {
        // 1. Role pre-check: must be instructor or admin
        SecurityUtils.checkInstructorOrAdmin(rolesHeader);

        // 2. Find existing active announcement
        Announcement announcement = announcementRepository.findByIdAndCourseIdAndIsDeletedFalse(id, courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Announcement", id));

        // 3. Fetch course and verify ownership
        CourseInternalResponse course = getCourseOrThrow(courseId);
        boolean isAdmin = SecurityUtils.isAdmin(rolesHeader);
        if (!isAdmin && (course.instructorId() == null || !course.instructorId().equals(userId))) {
            throw new ForbiddenOperationException("Access denied: only course instructor or admin may update announcements for course " + courseId);
        }

        // 4. Update title and content, mark as edited
        announcement.setTitle(request.title());
        announcement.setContent(request.content());
        announcement.setIsEdited(true);
        Announcement updated = announcementRepository.save(announcement);

        // Per BR-COMM-07: Do not emit new outbox event on update to avoid spamming students
        return announcementMapper.toAnnouncementResponse(updated);
    }

    @Transactional
    public void deleteAnnouncement(UUID courseId, UUID id, UUID userId, String rolesHeader) {
        // 1. Role pre-check: must be instructor or admin
        SecurityUtils.checkInstructorOrAdmin(rolesHeader);

        // 2. Find existing active announcement
        Announcement announcement = announcementRepository.findByIdAndCourseIdAndIsDeletedFalse(id, courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Announcement", id));

        // 3. Fetch course and verify ownership
        CourseInternalResponse course = getCourseOrThrow(courseId);
        boolean isAdmin = SecurityUtils.isAdmin(rolesHeader);
        if (!isAdmin && (course.instructorId() == null || !course.instructorId().equals(userId))) {
            throw new ForbiddenOperationException("Access denied: only course instructor or admin may delete announcements for course " + courseId);
        }

        // 4. Soft delete announcement
        announcement.setIsDeleted(true);
        announcement.setDeletedAt(OffsetDateTime.now());
        announcementRepository.save(announcement);
    }

    private CourseInternalResponse getCourseOrThrow(UUID courseId) {
        CourseInternalResponse course = null;
        try {
            course = courseClient.getCourseById(courseId);
        } catch (Exception e) {
            log.warn("Failed to get course by id: {}", e.getMessage());
        }

        if (course == null) {
            try {
                CourseStatusResponse status = courseClient.getCourseStatus(courseId);
                if (status != null) {
                    course = CourseInternalResponse.builder()
                            .courseId(status.courseId())
                            .instructorId(status.instructorId())
                            .title(status.title())
                            .status(status.status())
                            .build();
                }
            } catch (Exception e) {
                log.warn("Failed to get course status: {}", e.getMessage());
            }
        }

        if (course == null) {
            throw new ServiceUnavailableException(CommunityErrorCode.COURSE_SERVICE_UNAVAILABLE,
                    "Course service is unavailable to verify course: " + courseId);
        }

        return course;
    }

    private void publishAnnouncementOutboxEvent(Announcement announcement) {
        try {
            Map<String, Object> payloadMap = new HashMap<>();
            payloadMap.put("announcementId", announcement.getId().toString());
            payloadMap.put("courseId", announcement.getCourseId().toString());
            payloadMap.put("instructorId", announcement.getInstructorId().toString());
            payloadMap.put("title", announcement.getTitle());
            payloadMap.put("content", announcement.getContent());
            payloadMap.put("createdAt", announcement.getCreatedAt() != null
                    ? announcement.getCreatedAt().toString()
                    : OffsetDateTime.now().toString());

            Map<String, Object> envelope = new HashMap<>();
            envelope.put("eventId", UUID.randomUUID().toString());
            envelope.put("eventType", "ANNOUNCEMENT_POSTED");
            envelope.put("occurredAt", OffsetDateTime.now().toString());
            envelope.put("timestamp", OffsetDateTime.now().toString());
            envelope.put("producer", "community-service");
            envelope.put("aggregateType", "COURSE_ANNOUNCEMENT");
            envelope.put("aggregateId", announcement.getId().toString());
            envelope.put("payload", payloadMap);
            envelope.put("traceId", UUID.randomUUID().toString());

            String jsonPayload = objectMapper.writeValueAsString(envelope);

            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .aggregateType("COURSE_ANNOUNCEMENT")
                    .aggregateId(announcement.getId())
                    .eventType("ANNOUNCEMENT_POSTED")
                    .payload(jsonPayload)
                    .status(OutboxStatus.PENDING)
                    .build();
            outboxEventRepository.save(outboxEvent);
        } catch (Exception e) {
            log.error("Failed to persist outbox event for announcement id={}: {}",
                    announcement.getId(), e.getMessage(), e);
        }
    }
}
