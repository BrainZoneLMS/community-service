package vn.edu.lms.community.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import vn.edu.lms.community.client.CourseClient;
import vn.edu.lms.community.client.EnrollmentClient;
import vn.edu.lms.community.client.dto.CourseInternalResponse;
import vn.edu.lms.community.client.dto.CourseStatusResponse;
import vn.edu.lms.community.client.dto.EnrollmentCheckResponse;
import vn.edu.lms.community.domain.entity.CourseReview;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.domain.enums.OutboxStatus;
import vn.edu.lms.community.dto.request.CreateReviewRequest;
import vn.edu.lms.community.dto.request.UpdateReviewRequest;
import vn.edu.lms.community.dto.response.CourseRatingBreakdownResponse;
import vn.edu.lms.community.dto.response.CourseReviewResponse;
import vn.edu.lms.community.dto.response.CourseReviewSummaryResponse;
import vn.edu.lms.community.dto.response.CreateReviewResponse;
import vn.edu.lms.community.exception.AlreadyReviewedException;
import vn.edu.lms.community.exception.CommunityErrorCode;
import vn.edu.lms.community.exception.CourseNotPublishedException;
import vn.edu.lms.community.exception.InvalidRatingValueException;
import vn.edu.lms.community.exception.NotEnrolledException;
import vn.edu.lms.community.exception.ResourceNotFoundException;
import vn.edu.lms.community.exception.ServiceUnavailableException;
import vn.edu.lms.community.mapper.CourseReviewMapper;
import vn.edu.lms.community.repository.CourseReviewRepository;
import vn.edu.lms.community.repository.OutboxEventRepository;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseReviewService {

    CourseReviewRepository courseReviewRepository;
    CourseReviewMapper courseReviewMapper;
    CourseClient courseClient;
    EnrollmentClient enrollmentClient;
    OutboxEventRepository outboxEventRepository;
    ObjectMapper objectMapper;

    /**
     * 1. POST /api/v1/courses/{courseId}/reviews
     * Creates a new review or reactivates a previously soft-deleted review.
     */
    @Transactional
    public CreateReviewResponse createReview(UUID courseId, UUID studentId, CreateReviewRequest request) {
        if (request.rating() == null || request.rating() < 1 || request.rating() > 5) {
            throw new InvalidRatingValueException(request.rating() != null ? request.rating().intValue() : null);
        }

        validateCoursePublished(courseId);
        validateEnrollmentActive(studentId, courseId);

        Optional<CourseReview> existingOpt = courseReviewRepository.findByCourseIdAndStudentId(courseId, studentId);
        CourseReview reviewToSave;
        String action;
        if (existingOpt.isPresent()) {
            CourseReview existing = existingOpt.get();
            if (Boolean.FALSE.equals(existing.getIsDeleted())) {
                throw new AlreadyReviewedException(studentId, courseId);
            }
            // Reactivate previously soft-deleted review
            existing.setRating(request.rating());
            existing.setComment(request.comment());
            existing.setIsDeleted(false);
            existing.setDeletedAt(null);
            existing.setIsEdited(false);
            existing.setUpdatedAt(OffsetDateTime.now());
            reviewToSave = existing;
            action = "REACTIVATED";
        } else {
            reviewToSave = CourseReview.builder()
                    .courseId(courseId)
                    .studentId(studentId)
                    .rating(request.rating())
                    .comment(request.comment())
                    .isEdited(false)
                    .isDeleted(false)
                    .build();
            action = "CREATED";
        }

        CourseReview savedReview = courseReviewRepository.save(reviewToSave);
        emitOutboxEvent(savedReview, action);
        return courseReviewMapper.toCreateReviewResponse(savedReview);
    }

    /**
     * 2. GET /api/v1/courses/{courseId}/reviews
     * Returns paginated active reviews.
     */
    @Transactional(readOnly = true)
    public Page<CourseReviewResponse> getReviews(UUID courseId, Short rating, Pageable pageable) {
        Page<CourseReview> page = (rating != null)
                ? courseReviewRepository.findByCourseIdAndRatingAndIsDeletedFalse(courseId, rating, pageable)
                : courseReviewRepository.findByCourseIdAndIsDeletedFalse(courseId, pageable);
        return page.map(courseReviewMapper::toCourseReviewResponse);
    }

    /**
     * 3. GET /api/v1/courses/{courseId}/reviews/summary
     * Calculates average rating rounded to 1 decimal place, total reviews, and star breakdown.
     */
    @Transactional(readOnly = true)
    public CourseReviewSummaryResponse getReviewSummary(UUID courseId) {
        List<CourseReview> reviews = courseReviewRepository.findByCourseIdAndIsDeletedFalse(courseId);
        long total = reviews.size();
        Map<String, Long> breakdown = new LinkedHashMap<>();
        for (int i = 5; i >= 1; i--) {
            breakdown.put("star" + i + "Count", 0L);
        }
        Map<String, Double> breakdownPercent = new LinkedHashMap<>();
        for (int i = 5; i >= 1; i--) {
            breakdownPercent.put("star" + i + "Percent", 0.0);
        }

        if (total == 0) {
            return new CourseReviewSummaryResponse(courseId, 0.0, 0L, breakdown, breakdownPercent);
        }

        long sumRating = 0;
        for (CourseReview r : reviews) {
            sumRating += r.getRating();
            String key = "star" + r.getRating() + "Count";
            breakdown.put(key, breakdown.getOrDefault(key, 0L) + 1L);
        }

        double avg = (double) sumRating / total;
        double roundedAvg = Math.round(avg * 10.0) / 10.0;

        for (int i = 5; i >= 1; i--) {
            long count = breakdown.get("star" + i + "Count");
            double percent = Math.round(((double) count / total * 100.0) * 10.0) / 10.0;
            breakdownPercent.put("star" + i + "Percent", percent);
        }

        return new CourseReviewSummaryResponse(courseId, roundedAvg, total, breakdown, breakdownPercent);
    }

    /**
     * 4. GET /api/v1/courses/{courseId}/reviews/me
     * Returns the authenticated student's active review.
     */
    @Transactional(readOnly = true)
    public CourseReviewResponse getMyReview(UUID courseId, UUID studentId) {
        CourseReview review = courseReviewRepository.findByCourseIdAndStudentIdAndIsDeletedFalse(courseId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Review for course", courseId));
        return courseReviewMapper.toCourseReviewResponse(review);
    }

    /**
     * 5. PUT /api/v1/courses/{courseId}/reviews/me
     * Updates the authenticated student's review and emits COURSE_REVIEWED outbox event.
     */
    @Transactional
    public CourseReviewResponse updateMyReview(UUID courseId, UUID studentId, UpdateReviewRequest request) {
        if (request.rating() == null || request.rating() < 1 || request.rating() > 5) {
            throw new InvalidRatingValueException(request.rating() != null ? request.rating().intValue() : null);
        }

        CourseReview review = courseReviewRepository.findByCourseIdAndStudentIdAndIsDeletedFalse(courseId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Review for course", courseId));

        review.setRating(request.rating());
        review.setComment(request.comment());
        review.setIsEdited(true);
        review.setUpdatedAt(OffsetDateTime.now());

        CourseReview updated = courseReviewRepository.save(review);
        emitOutboxEvent(updated, "UPDATED");
        return courseReviewMapper.toCourseReviewResponse(updated);
    }

    /**
     * 6. DELETE /api/v1/courses/{courseId}/reviews/me
     * Soft deletes the authenticated student's review.
     */
    @Transactional
    public void deleteMyReview(UUID courseId, UUID studentId) {
        CourseReview review = courseReviewRepository.findByCourseIdAndStudentIdAndIsDeletedFalse(courseId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Review for course", courseId));

        review.setIsDeleted(true);
        review.setDeletedAt(OffsetDateTime.now());
        review.setUpdatedAt(OffsetDateTime.now());

        courseReviewRepository.save(review);
        emitOutboxEvent(review, "DELETED");
    }

    /**
     * 7. GET /internal/reviews/courses/{courseId}/breakdown
     * Returns rating aggregates and star breakdown for BFF / course-service.
     */
    @Transactional(readOnly = true)
    public CourseRatingBreakdownResponse getInternalBreakdown(UUID courseId) {
        List<CourseReview> reviews = courseReviewRepository.findByCourseIdAndIsDeletedFalseOrderByCreatedAtDesc(courseId);
        long total = reviews.size();
        Map<String, Long> starBreakdown = new LinkedHashMap<>();
        for (int i = 5; i >= 1; i--) {
            starBreakdown.put(String.valueOf(i), 0L);
        }

        if (total == 0) {
            return new CourseRatingBreakdownResponse(courseId, 0.0, 0L, starBreakdown, List.of());
        }

        long sumRating = 0;
        for (CourseReview r : reviews) {
            sumRating += r.getRating();
            String key = String.valueOf(r.getRating());
            starBreakdown.put(key, starBreakdown.getOrDefault(key, 0L) + 1L);
        }

        double avg = Math.round(((double) sumRating / total) * 100.0) / 100.0;

        List<CourseRatingBreakdownResponse.RecentReviewSummary> recentSummaries = reviews.stream()
                .limit(5)
                .map(r -> new CourseRatingBreakdownResponse.RecentReviewSummary(
                        r.getId(),
                        "Student " + r.getStudentId().toString().substring(0, Math.min(8, r.getStudentId().toString().length())),
                        r.getRating(),
                        r.getComment() != null ? (r.getComment().length() > 50 ? r.getComment().substring(0, 50) + "..." : r.getComment()) : "",
                        r.getCreatedAt()
                ))
                .toList();

        return new CourseRatingBreakdownResponse(courseId, avg, total, starBreakdown, recentSummaries);
    }

    private void validateCoursePublished(UUID courseId) {
        CourseInternalResponse course;
        try {
            course = courseClient.getCourseById(courseId);
        } catch (Exception ex) {
            throw new ServiceUnavailableException(
                    CommunityErrorCode.COURSE_SERVICE_UNAVAILABLE,
                    "Course service is unavailable: " + ex.getMessage(),
                    ex
            );
        }
        if (course != null) {
            if (!"PUBLISHED".equalsIgnoreCase(course.status())) {
                throw new CourseNotPublishedException(courseId, course.status());
            }
            return;
        }

        CourseStatusResponse statusResp;
        try {
            statusResp = courseClient.getCourseStatus(courseId);
        } catch (Exception ex) {
            throw new ServiceUnavailableException(
                    CommunityErrorCode.COURSE_SERVICE_UNAVAILABLE,
                    "Course service is unavailable: " + ex.getMessage(),
                    ex
            );
        }
        if (statusResp == null) {
            throw new ServiceUnavailableException(
                    CommunityErrorCode.COURSE_SERVICE_UNAVAILABLE,
                    "Course service returned null status for courseId: " + courseId
            );
        }
        if (!statusResp.isPublished()) {
            throw new CourseNotPublishedException(courseId, statusResp.status());
        }
    }

    private void validateEnrollmentActive(UUID studentId, UUID courseId) {
        EnrollmentCheckResponse check;
        try {
            check = enrollmentClient.checkEnrollment(studentId, courseId);
        } catch (Exception ex) {
            throw new ServiceUnavailableException(
                    CommunityErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE,
                    "Enrollment service is unavailable: " + ex.getMessage(),
                    ex
            );
        }
        if (check == null) {
            throw new ServiceUnavailableException(
                    CommunityErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE,
                    "Enrollment service returned null check for studentId=" + studentId + ", courseId=" + courseId
            );
        }
        if (!check.isActive()) {
            throw new NotEnrolledException(studentId, courseId);
        }
    }

    private void emitOutboxEvent(CourseReview review, String action) {
        try {
            UUID aggregateId = review.getId() != null ? review.getId() : UUID.randomUUID();
            Map<String, Object> eventEnvelope = new LinkedHashMap<>();
            eventEnvelope.put("eventId", UUID.randomUUID().toString());
            eventEnvelope.put("eventType", "COURSE_REVIEWED");
            eventEnvelope.put("occurredAt", OffsetDateTime.now(ZoneOffset.UTC).toString());
            eventEnvelope.put("timestamp", OffsetDateTime.now(ZoneOffset.UTC).toString());
            eventEnvelope.put("aggregateType", "COURSE_REVIEW");
            eventEnvelope.put("aggregateId", aggregateId.toString());
            eventEnvelope.put("producer", "community-service");
            eventEnvelope.put("version", "1.0");
            eventEnvelope.put("correlationId", UUID.randomUUID().toString());
            eventEnvelope.put("traceId", UUID.randomUUID().toString());

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("reviewId", aggregateId.toString());
            data.put("courseId", review.getCourseId() != null ? review.getCourseId().toString() : null);
            data.put("studentId", review.getStudentId() != null ? review.getStudentId().toString() : null);
            data.put("rating", review.getRating());
            data.put("comment", review.getComment());
            data.put("isEdited", review.getIsEdited());
            data.put("isDeleted", review.getIsDeleted());
            data.put("action", action);
            eventEnvelope.put("payload", data);

            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .aggregateType("COURSE_REVIEW")
                    .aggregateId(aggregateId)
                    .eventType("COURSE_REVIEWED")
                    .payload(objectMapper != null ? objectMapper.writeValueAsString(eventEnvelope) : "{}")
                    .status(OutboxStatus.PENDING)
                    .build();

            outboxEventRepository.save(outboxEvent);
        } catch (Exception ex) {
            log.error("Failed to persist outbox event for review id={}: {}", review.getId(), ex.getMessage(), ex);
        }
    }
}
