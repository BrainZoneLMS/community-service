package vn.edu.lms.community.service;

import com.fasterxml.jackson.core.JsonProcessingException;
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
import vn.edu.lms.community.domain.entity.LessonQuestion;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.domain.entity.QaAnswer;
import vn.edu.lms.community.domain.enums.OutboxStatus;
import vn.edu.lms.community.dto.request.CreateQuestionRequest;
import vn.edu.lms.community.dto.request.PinQuestionRequest;
import vn.edu.lms.community.dto.request.ResolveQuestionRequest;
import vn.edu.lms.community.dto.request.UpdateQuestionRequest;
import vn.edu.lms.community.dto.response.AnswerResponse;
import vn.edu.lms.community.dto.response.QuestionDetailResponse;
import vn.edu.lms.community.dto.response.QuestionSummaryResponse;
import vn.edu.lms.community.exception.*;
import vn.edu.lms.community.mapper.LessonQuestionMapper;
import vn.edu.lms.community.mapper.QaAnswerMapper;
import vn.edu.lms.community.repository.LessonQuestionRepository;
import vn.edu.lms.community.repository.OutboxEventRepository;
import vn.edu.lms.community.repository.QaAnswerRepository;
import vn.edu.lms.community.repository.specification.LessonQuestionSpecifications;
import vn.edu.lms.community.util.SecurityUtils;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class LessonQuestionService {

    LessonQuestionRepository questionRepository;
    QaAnswerRepository qaAnswerRepository;
    OutboxEventRepository outboxEventRepository;
    CourseClient courseClient;
    LessonQuestionMapper questionMapper;
    QaAnswerMapper qaAnswerMapper;
    ObjectMapper objectMapper;

    @Transactional
    public QuestionDetailResponse createQuestion(UUID lessonId, UUID studentId, String roles, CreateQuestionRequest request) {
        if (roles != null && !roles.isBlank()) {
            SecurityUtils.checkStudentOrAdmin(roles);
        }

        if (request.videoTimestampSeconds() != null && request.videoTimestampSeconds() < 0) {
            throw new IllegalArgumentException("Video timestamp must be non-negative");
        }

        CourseInternalResponse course;
        try {
            course = courseClient.getCourseById(request.courseId());
        } catch (Exception ex) {
            log.error("CourseClient error when fetching course {}: {}", request.courseId(), ex.getMessage());
            throw new ServiceUnavailableException("Course service is unavailable", CommunityErrorCode.COURSE_SERVICE_UNAVAILABLE);
        }

        if (course == null) {
            throw new ServiceUnavailableException("Course service returned null", CommunityErrorCode.COURSE_SERVICE_UNAVAILABLE);
        }

        if (!"PUBLISHED".equalsIgnoreCase(course.status())) {
            throw new CourseNotPublishedException("Course is not published: " + request.courseId());
        }

        LessonQuestion question = LessonQuestion.builder()
                .courseId(request.courseId())
                .lessonId(lessonId)
                .studentId(studentId)
                .title(request.title().trim())
                .content(request.content().trim())
                .videoTimestampSeconds(request.videoTimestampSeconds())
                .isPinned(false)
                .isResolved(false)
                .isEdited(false)
                .isDeleted(false)
                .build();

        LessonQuestion saved = questionRepository.save(question);

        recordOutboxEvent("QA_THREAD", saved.getId(), "QA_QUESTION_POSTED", Map.of(
                "threadId", saved.getId(),
                "courseId", saved.getCourseId(),
                "lessonId", saved.getLessonId(),
                "studentId", saved.getStudentId(),
                "title", saved.getTitle(),
                "action", "CREATED"
        ));

        return questionMapper.toDetailResponse(saved, 0, List.of());
    }

    @Transactional(readOnly = true)
    public Page<QuestionSummaryResponse> getLessonThreads(UUID lessonId, Boolean isResolved, String keyword, Pageable pageable) {
        Pageable effectivePageable = pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(
                        pageable.getPageNumber(),
                        pageable.getPageSize(),
                        Sort.by(Sort.Order.desc("isPinned"), Sort.Order.desc("createdAt"))
                );
        Page<LessonQuestion> threadPage = questionRepository.findAll(
                LessonQuestionSpecifications.filterLessonThreads(lessonId, isResolved, keyword),
                effectivePageable
        );
        return threadPage.map(thread -> {
            int answersCount = qaAnswerRepository.countByThreadIdAndIsDeletedFalse(thread.getId());
            return questionMapper.toSummaryResponse(thread, answersCount);
        });
    }

    @Transactional(readOnly = true)
    public QuestionDetailResponse getThreadDetail(UUID threadId) {
        LessonQuestion question = questionRepository.findById(threadId)
                .orElseThrow(() -> new ResourceNotFoundException("Thread not found with ID: " + threadId));

        if (Boolean.TRUE.equals(question.getIsDeleted())) {
            throw new ResourceNotFoundException("Thread not found with ID: " + threadId);
        }

        List<QaAnswer> allAnswers = qaAnswerRepository.findByThreadIdOrderByCreatedAtAsc(threadId);

        // Group active replies by parentId
        Map<UUID, List<AnswerResponse>> repliesByParentId = new LinkedHashMap<>();
        for (QaAnswer a : allAnswers) {
            if (a.getParentId() != null && !Boolean.TRUE.equals(a.getIsDeleted())) {
                repliesByParentId.computeIfAbsent(a.getParentId(), k -> new ArrayList<>())
                        .add(qaAnswerMapper.toAnswerResponse(a, List.of()));
            }
        }

        // Build 2-tier tree of root answers
        List<AnswerResponse> rootAnswerResponses = new ArrayList<>();
        int activeCount = 0;

        for (QaAnswer a : allAnswers) {
            if (!Boolean.TRUE.equals(a.getIsDeleted())) {
                activeCount++;
            }

            if (a.getParentId() == null) {
                List<AnswerResponse> replies = repliesByParentId.getOrDefault(a.getId(), List.of());
                // Soft-deleted root is displayed only if it has replies to preserve thread continuity
                if (!Boolean.TRUE.equals(a.getIsDeleted()) || !replies.isEmpty()) {
                    rootAnswerResponses.add(qaAnswerMapper.toAnswerResponse(a, replies));
                }
            }
        }

        return questionMapper.toDetailResponse(question, activeCount, rootAnswerResponses);
    }

    @Transactional
    public QuestionDetailResponse updateThread(UUID threadId, UUID userId, String roles, UpdateQuestionRequest request) {
        LessonQuestion question = questionRepository.findById(threadId)
                .orElseThrow(() -> new ResourceNotFoundException("Thread not found with ID: " + threadId));

        if (Boolean.TRUE.equals(question.getIsDeleted())) {
            throw new ResourceNotFoundException("Thread not found with ID: " + threadId);
        }

        SecurityUtils.checkOwnershipOrAdmin(userId, question.getStudentId(), roles);

        question.setTitle(request.title().trim());
        question.setContent(request.content().trim());
        question.setIsEdited(true);

        LessonQuestion saved = questionRepository.save(question);
        int answersCount = qaAnswerRepository.countByThreadIdAndIsDeletedFalse(threadId);
        return questionMapper.toDetailResponse(saved, answersCount, List.of());
    }

    @Transactional
    public void deleteThread(UUID threadId, UUID userId, String roles) {
        LessonQuestion question = questionRepository.findById(threadId)
                .orElseThrow(() -> new ResourceNotFoundException("Thread not found with ID: " + threadId));

        if (Boolean.TRUE.equals(question.getIsDeleted())) {
            throw new ResourceNotFoundException("Thread not found with ID: " + threadId);
        }

        SecurityUtils.checkOwnershipOrAdmin(userId, question.getStudentId(), roles);

        boolean hasAnswers = qaAnswerRepository.existsByThreadIdAndIsDeletedFalse(threadId);

        question.setIsDeleted(true);
        question.setDeletedAt(OffsetDateTime.now());
        if (hasAnswers) {
            question.setTitle("[Bình luận này đã bị xóa bởi tác giả]");
            question.setContent("[Bình luận này đã bị xóa bởi tác giả]");
        }
        questionRepository.save(question);
    }

    @Transactional
    public QuestionDetailResponse pinThread(UUID threadId, UUID userId, String roles, PinQuestionRequest request) {
        LessonQuestion question = questionRepository.findById(threadId)
                .orElseThrow(() -> new ResourceNotFoundException("Thread not found with ID: " + threadId));

        if (Boolean.TRUE.equals(question.getIsDeleted())) {
            throw new ResourceNotFoundException("Thread not found with ID: " + threadId);
        }

        SecurityUtils.checkInstructorOrAdmin(roles);

        if (!SecurityUtils.isAdmin(roles)) {
            CourseInternalResponse course;
            try {
                course = courseClient.getCourseById(question.getCourseId());
            } catch (Exception ex) {
                log.error("CourseClient error when checking course instructor for pin {}: {}", question.getCourseId(), ex.getMessage());
                throw new ServiceUnavailableException("Course service is unavailable", CommunityErrorCode.COURSE_SERVICE_UNAVAILABLE);
            }
            if (course == null || !userId.equals(course.instructorId())) {
                throw new ForbiddenOperationException("Access denied: only course instructor or admin can pin threads");
            }
        }

        question.setIsPinned(request.isPinned());
        LessonQuestion saved = questionRepository.save(question);
        int answersCount = qaAnswerRepository.countByThreadIdAndIsDeletedFalse(threadId);
        return questionMapper.toDetailResponse(saved, answersCount, List.of());
    }

    @Transactional
    public QuestionDetailResponse resolveThread(UUID threadId, UUID userId, String roles, ResolveQuestionRequest request) {
        LessonQuestion question = questionRepository.findById(threadId)
                .orElseThrow(() -> new ResourceNotFoundException("Thread not found with ID: " + threadId));

        if (Boolean.TRUE.equals(question.getIsDeleted())) {
            throw new ResourceNotFoundException("Thread not found with ID: " + threadId);
        }

        boolean isAuthor = userId.equals(question.getStudentId());
        boolean isAdmin = SecurityUtils.isAdmin(roles);
        boolean isInstructorOfCourse = false;

        if (!isAuthor && !isAdmin && SecurityUtils.isInstructor(roles)) {
            try {
                CourseInternalResponse course = courseClient.getCourseById(question.getCourseId());
                if (course != null && userId.equals(course.instructorId())) {
                    isInstructorOfCourse = true;
                }
            } catch (Exception ex) {
                log.warn("Failed to verify course instructor: {}", ex.getMessage());
            }
        }

        if (!isAuthor && !isAdmin && !isInstructorOfCourse) {
            throw new ForbiddenOperationException("Access denied: only thread author, course instructor, or admin can resolve threads");
        }

        question.setIsResolved(request.isResolved());
        LessonQuestion saved = questionRepository.save(question);
        int answersCount = qaAnswerRepository.countByThreadIdAndIsDeletedFalse(threadId);
        return questionMapper.toDetailResponse(saved, answersCount, List.of());
    }

    private void recordOutboxEvent(String aggregateType, UUID aggregateId, String eventType, Map<String, Object> payloadMap) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", UUID.randomUUID().toString());
        envelope.put("eventType", eventType);
        envelope.put("occurredAt", Instant.now().toString());
        envelope.put("producer", "community-service");
        envelope.put("version", "1.0");
        envelope.put("correlationId", UUID.randomUUID().toString());
        envelope.put("payload", payloadMap);

        try {
            String payloadJson = objectMapper.writeValueAsString(envelope);
            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .aggregateType(aggregateType)
                    .aggregateId(aggregateId)
                    .eventType(eventType)
                    .payload(payloadJson)
                    .status(OutboxStatus.PENDING)
                    .build();
            outboxEventRepository.save(outboxEvent);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox event {}: {}", eventType, e.getMessage(), e);
            throw new IllegalStateException("Failed to serialize outbox event payload", e);
        }
    }
}
