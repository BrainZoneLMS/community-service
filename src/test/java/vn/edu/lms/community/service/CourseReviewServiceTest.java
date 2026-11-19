package vn.edu.lms.community.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import vn.edu.lms.community.client.CourseClient;
import vn.edu.lms.community.client.EnrollmentClient;
import vn.edu.lms.community.client.dto.CourseInternalResponse;
import vn.edu.lms.community.client.dto.EnrollmentCheckResponse;
import vn.edu.lms.community.domain.entity.CourseReview;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.dto.request.CreateReviewRequest;
import vn.edu.lms.community.dto.request.UpdateReviewRequest;
import vn.edu.lms.community.dto.response.CourseRatingBreakdownResponse;
import vn.edu.lms.community.dto.response.CourseReviewResponse;
import vn.edu.lms.community.dto.response.CourseReviewSummaryResponse;
import vn.edu.lms.community.dto.response.CreateReviewResponse;
import vn.edu.lms.community.exception.AlreadyReviewedException;
import vn.edu.lms.community.exception.CourseNotPublishedException;
import vn.edu.lms.community.exception.InvalidRatingValueException;
import vn.edu.lms.community.exception.NotEnrolledException;
import vn.edu.lms.community.exception.ResourceNotFoundException;
import vn.edu.lms.community.exception.ServiceUnavailableException;
import vn.edu.lms.community.mapper.CourseReviewMapper;
import vn.edu.lms.community.repository.CourseReviewRepository;
import vn.edu.lms.community.repository.OutboxEventRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseReviewServiceTest {

    @Mock
    private CourseReviewRepository courseReviewRepository;

    @Mock
    private CourseReviewMapper courseReviewMapper;

    @Mock
    private CourseClient courseClient;

    @Mock
    private EnrollmentClient enrollmentClient;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private CourseReviewService courseReviewService;

    @Nested
    @DisplayName("createReview Tests")
    class CreateReviewUnitTests {

        @Test
        @DisplayName("createReview should succeed when course is published, student enrolled, and no prior review")
        void testCreateReview_Success() {
            UUID courseId = UUID.randomUUID();
            UUID studentId = UUID.randomUUID();
            UUID reviewId = UUID.randomUUID();

            CreateReviewRequest request = new CreateReviewRequest((short) 5, "Khóa học tuyệt vời!");

            CourseInternalResponse course = CourseInternalResponse.builder()
                    .courseId(courseId)
                    .status("PUBLISHED")
                    .build();
            when(courseClient.getCourseById(courseId)).thenReturn(course);

            EnrollmentCheckResponse enrollment = EnrollmentCheckResponse.builder()
                    .studentId(studentId)
                    .courseId(courseId)
                    .enrolled(true)
                    .status("ACTIVE")
                    .build();
            when(enrollmentClient.checkEnrollment(studentId, courseId)).thenReturn(enrollment);

            when(courseReviewRepository.findByCourseIdAndStudentId(courseId, studentId))
                    .thenReturn(Optional.empty());

            CourseReview savedEntity = CourseReview.builder()
                    .id(reviewId)
                    .courseId(courseId)
                    .studentId(studentId)
                    .rating((short) 5)
                    .comment("Khóa học tuyệt vời!")
                    .isEdited(false)
                    .isDeleted(false)
                    .createdAt(OffsetDateTime.now())
                    .build();

            CreateReviewResponse expectedResponse = new CreateReviewResponse(
                    reviewId, courseId, studentId, (short) 5, "Khóa học tuyệt vời!", false, savedEntity.getCreatedAt()
            );

            when(courseReviewRepository.save(any(CourseReview.class))).thenReturn(savedEntity);
            when(courseReviewMapper.toCreateReviewResponse(savedEntity)).thenReturn(expectedResponse);

            CreateReviewResponse response = courseReviewService.createReview(courseId, studentId, request);

            assertThat(response).isNotNull();
            assertThat(response.id()).isEqualTo(reviewId);
            assertThat(response.rating()).isEqualTo((short) 5);

            verify(courseReviewRepository).save(any(CourseReview.class));
            verify(outboxEventRepository).save(any(OutboxEvent.class));
        }

        @Test
        @DisplayName("createReview should fail if rating is outside 1..5")
        void testCreateReview_InvalidRating() {
            UUID courseId = UUID.randomUUID();
            UUID studentId = UUID.randomUUID();
            CreateReviewRequest request = new CreateReviewRequest((short) 6, "Invalid");

            assertThatThrownBy(() -> courseReviewService.createReview(courseId, studentId, request))
                    .isInstanceOf(InvalidRatingValueException.class);
        }

        @Test
        @DisplayName("createReview should fail if course is not PUBLISHED")
        void testCreateReview_CourseNotPublished() {
            UUID courseId = UUID.randomUUID();
            UUID studentId = UUID.randomUUID();
            CreateReviewRequest request = new CreateReviewRequest((short) 4, "Draft course");

            CourseInternalResponse course = CourseInternalResponse.builder()
                    .courseId(courseId)
                    .status("DRAFT")
                    .build();
            when(courseClient.getCourseById(courseId)).thenReturn(course);

            assertThatThrownBy(() -> courseReviewService.createReview(courseId, studentId, request))
                    .isInstanceOf(CourseNotPublishedException.class);
        }

        @Test
        @DisplayName("createReview should fail if student is not enrolled")
        void testCreateReview_NotEnrolled() {
            UUID courseId = UUID.randomUUID();
            UUID studentId = UUID.randomUUID();
            CreateReviewRequest request = new CreateReviewRequest((short) 4, "Good");

            CourseInternalResponse course = CourseInternalResponse.builder()
                    .courseId(courseId)
                    .status("PUBLISHED")
                    .build();
            when(courseClient.getCourseById(courseId)).thenReturn(course);

            EnrollmentCheckResponse enrollment = EnrollmentCheckResponse.builder()
                    .studentId(studentId)
                    .courseId(courseId)
                    .enrolled(false)
                    .status("CANCELLED")
                    .build();
            when(enrollmentClient.checkEnrollment(studentId, courseId)).thenReturn(enrollment);

            assertThatThrownBy(() -> courseReviewService.createReview(courseId, studentId, request))
                    .isInstanceOf(NotEnrolledException.class);
        }

        @Test
        @DisplayName("createReview should fail with AlreadyReviewedException if active review exists")
        void testCreateReview_AlreadyReviewed() {
            UUID courseId = UUID.randomUUID();
            UUID studentId = UUID.randomUUID();
            CreateReviewRequest request = new CreateReviewRequest((short) 4, "Good");

            CourseInternalResponse course = CourseInternalResponse.builder()
                    .courseId(courseId)
                    .status("PUBLISHED")
                    .build();
            when(courseClient.getCourseById(courseId)).thenReturn(course);

            EnrollmentCheckResponse enrollment = EnrollmentCheckResponse.builder()
                    .studentId(studentId)
                    .courseId(courseId)
                    .enrolled(true)
                    .status("ACTIVE")
                    .build();
            when(enrollmentClient.checkEnrollment(studentId, courseId)).thenReturn(enrollment);

            CourseReview existing = CourseReview.builder()
                    .id(UUID.randomUUID())
                    .courseId(courseId)
                    .studentId(studentId)
                    .isDeleted(false)
                    .build();
            when(courseReviewRepository.findByCourseIdAndStudentId(courseId, studentId))
                    .thenReturn(Optional.of(existing));

            assertThatThrownBy(() -> courseReviewService.createReview(courseId, studentId, request))
                    .isInstanceOf(AlreadyReviewedException.class);
        }

        @Test
        @DisplayName("createReview should reactivate previously soft-deleted review")
        void testCreateReview_ReactivatesSoftDeleted() {
            UUID courseId = UUID.randomUUID();
            UUID studentId = UUID.randomUUID();
            UUID reviewId = UUID.randomUUID();
            CreateReviewRequest request = new CreateReviewRequest((short) 5, "Re-reviewed!");

            CourseInternalResponse course = CourseInternalResponse.builder()
                    .courseId(courseId)
                    .status("PUBLISHED")
                    .build();
            when(courseClient.getCourseById(courseId)).thenReturn(course);

            EnrollmentCheckResponse enrollment = EnrollmentCheckResponse.builder()
                    .studentId(studentId)
                    .courseId(courseId)
                    .enrolled(true)
                    .status("ACTIVE")
                    .build();
            when(enrollmentClient.checkEnrollment(studentId, courseId)).thenReturn(enrollment);

            CourseReview existingDeleted = CourseReview.builder()
                    .id(reviewId)
                    .courseId(courseId)
                    .studentId(studentId)
                    .rating((short) 2)
                    .comment("Old deleted comment")
                    .isDeleted(true)
                    .deletedAt(OffsetDateTime.now().minusDays(1))
                    .build();
            when(courseReviewRepository.findByCourseIdAndStudentId(courseId, studentId))
                    .thenReturn(Optional.of(existingDeleted));

            when(courseReviewRepository.save(existingDeleted)).thenReturn(existingDeleted);
            CreateReviewResponse expectedResponse = new CreateReviewResponse(
                    reviewId, courseId, studentId, (short) 5, "Re-reviewed!", false, OffsetDateTime.now()
            );
            when(courseReviewMapper.toCreateReviewResponse(existingDeleted)).thenReturn(expectedResponse);

            CreateReviewResponse response = courseReviewService.createReview(courseId, studentId, request);

            assertThat(response).isNotNull();
            assertThat(existingDeleted.getIsDeleted()).isFalse();
            assertThat(existingDeleted.getDeletedAt()).isNull();
            assertThat(existingDeleted.getRating()).isEqualTo((short) 5);
            verify(outboxEventRepository).save(any(OutboxEvent.class));
        }
    }

    @Nested
    @DisplayName("getReviews & getReviewSummary Tests")
    class GetReviewsUnitTests {

        @Test
        @DisplayName("getReviews with rating filter should invoke findByCourseIdAndRatingAndIsDeletedFalse")
        void testGetReviews_WithRatingFilter() {
            UUID courseId = UUID.randomUUID();
            Pageable pageable = PageRequest.of(0, 10);
            CourseReview review = CourseReview.builder().courseId(courseId).rating((short) 5).isDeleted(false).build();
            Page<CourseReview> entityPage = new PageImpl<>(List.of(review));

            when(courseReviewRepository.findByCourseIdAndRatingAndIsDeletedFalse(courseId, (short) 5, pageable))
                    .thenReturn(entityPage);

            CourseReviewResponse responseDto = new CourseReviewResponse(
                    UUID.randomUUID(), courseId, UUID.randomUUID(), (short) 5, "Good", false, OffsetDateTime.now(), OffsetDateTime.now()
            );
            when(courseReviewMapper.toCourseReviewResponse(review)).thenReturn(responseDto);

            Page<CourseReviewResponse> result = courseReviewService.getReviews(courseId, (short) 5, pageable);

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).rating()).isEqualTo((short) 5);
        }

        @Test
        @DisplayName("getReviewSummary should calculate average rounded to 1 decimal place and breakdown")
        void testGetReviewSummary_CalculatesAverage() {
            UUID courseId = UUID.randomUUID();
            CourseReview r1 = CourseReview.builder().rating((short) 5).isDeleted(false).build();
            CourseReview r2 = CourseReview.builder().rating((short) 4).isDeleted(false).build();
            CourseReview r3 = CourseReview.builder().rating((short) 5).isDeleted(false).build();

            when(courseReviewRepository.findByCourseIdAndIsDeletedFalse(courseId)).thenReturn(List.of(r1, r2, r3));

            CourseReviewSummaryResponse summary = courseReviewService.getReviewSummary(courseId);

            assertThat(summary.totalReviews()).isEqualTo(3L);
            assertThat(summary.averageRating()).isEqualTo(4.7); // (5 + 4 + 5) / 3 = 4.666 -> 4.7
            assertThat(summary.breakdown().get("star5Count")).isEqualTo(2L);
            assertThat(summary.breakdown().get("star4Count")).isEqualTo(1L);
        }

        @Test
        @DisplayName("getReviewSummary for empty course should return safe defaults (0.0 / 0)")
        void testGetReviewSummary_EmptyCourse_SafeDefaults() {
            UUID courseId = UUID.randomUUID();
            when(courseReviewRepository.findByCourseIdAndIsDeletedFalse(courseId)).thenReturn(List.of());

            CourseReviewSummaryResponse summary = courseReviewService.getReviewSummary(courseId);

            assertThat(summary.totalReviews()).isEqualTo(0L);
            assertThat(summary.averageRating()).isEqualTo(0.0);
            assertThat(summary.breakdown().get("star5Count")).isEqualTo(0L);
        }
    }

    @Nested
    @DisplayName("getMyReview, updateMyReview & deleteMyReview Tests")
    class MyReviewUnitTests {

        @Test
        @DisplayName("getMyReview returns active review when found")
        void testGetMyReview_Success() {
            UUID courseId = UUID.randomUUID();
            UUID studentId = UUID.randomUUID();
            CourseReview review = CourseReview.builder().courseId(courseId).studentId(studentId).rating((short) 5).isDeleted(false).build();
            CourseReviewResponse dto = new CourseReviewResponse(UUID.randomUUID(), courseId, studentId, (short) 5, "Good", false, OffsetDateTime.now(), OffsetDateTime.now());

            when(courseReviewRepository.findByCourseIdAndStudentIdAndIsDeletedFalse(courseId, studentId))
                    .thenReturn(Optional.of(review));
            when(courseReviewMapper.toCourseReviewResponse(review)).thenReturn(dto);

            CourseReviewResponse result = courseReviewService.getMyReview(courseId, studentId);
            assertThat(result).isNotNull();
            assertThat(result.rating()).isEqualTo((short) 5);
        }

        @Test
        @DisplayName("getMyReview throws ResourceNotFoundException when review does not exist")
        void testGetMyReview_NotFound() {
            UUID courseId = UUID.randomUUID();
            UUID studentId = UUID.randomUUID();

            when(courseReviewRepository.findByCourseIdAndStudentIdAndIsDeletedFalse(courseId, studentId))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> courseReviewService.getMyReview(courseId, studentId))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        @DisplayName("updateMyReview updates rating/comment, sets isEdited=true, and emits outbox event")
        void testUpdateMyReview_Success() {
            UUID courseId = UUID.randomUUID();
            UUID studentId = UUID.randomUUID();
            UUID reviewId = UUID.randomUUID();
            CourseReview review = CourseReview.builder().id(reviewId).courseId(courseId).studentId(studentId).rating((short) 3).isEdited(false).isDeleted(false).build();
            UpdateReviewRequest request = new UpdateReviewRequest((short) 5, "Updated comment");

            when(courseReviewRepository.findByCourseIdAndStudentIdAndIsDeletedFalse(courseId, studentId))
                    .thenReturn(Optional.of(review));
            when(courseReviewRepository.save(review)).thenReturn(review);
            CourseReviewResponse dto = new CourseReviewResponse(reviewId, courseId, studentId, (short) 5, "Updated comment", true, OffsetDateTime.now(), OffsetDateTime.now());
            when(courseReviewMapper.toCourseReviewResponse(review)).thenReturn(dto);

            CourseReviewResponse updated = courseReviewService.updateMyReview(courseId, studentId, request);

            assertThat(updated.isEdited()).isTrue();
            assertThat(review.getRating()).isEqualTo((short) 5);
            assertThat(review.getIsEdited()).isTrue();
            verify(outboxEventRepository).save(any(OutboxEvent.class));
        }

        @Test
        @DisplayName("deleteMyReview marks isDeleted=true, sets deletedAt, and emits outbox event")
        void testDeleteMyReview_Success() {
            UUID courseId = UUID.randomUUID();
            UUID studentId = UUID.randomUUID();
            UUID reviewId = UUID.randomUUID();
            CourseReview review = CourseReview.builder().id(reviewId).courseId(courseId).studentId(studentId).isDeleted(false).build();

            when(courseReviewRepository.findByCourseIdAndStudentIdAndIsDeletedFalse(courseId, studentId))
                    .thenReturn(Optional.of(review));

            courseReviewService.deleteMyReview(courseId, studentId);

            assertThat(review.getIsDeleted()).isTrue();
            assertThat(review.getDeletedAt()).isNotNull();
            verify(courseReviewRepository).save(review);
            verify(outboxEventRepository).save(any(OutboxEvent.class));
        }
    }

    @Nested
    @DisplayName("getInternalBreakdown Tests")
    class InternalBreakdownUnitTests {

        @Test
        @DisplayName("getInternalBreakdown returns correct aggregates and recent reviews")
        void testGetInternalBreakdown_Success() {
            UUID courseId = UUID.randomUUID();
            CourseReview r1 = CourseReview.builder().id(UUID.randomUUID()).courseId(courseId).studentId(UUID.randomUUID()).rating((short) 5).comment("Great").createdAt(OffsetDateTime.now()).isDeleted(false).build();
            CourseReview r2 = CourseReview.builder().id(UUID.randomUUID()).courseId(courseId).studentId(UUID.randomUUID()).rating((short) 4).comment("Good").createdAt(OffsetDateTime.now()).isDeleted(false).build();

            when(courseReviewRepository.findByCourseIdAndIsDeletedFalseOrderByCreatedAtDesc(courseId))
                    .thenReturn(List.of(r1, r2));

            CourseRatingBreakdownResponse response = courseReviewService.getInternalBreakdown(courseId);

            assertThat(response.courseId()).isEqualTo(courseId);
            assertThat(response.totalReviews()).isEqualTo(2L);
            assertThat(response.ratingAvg()).isEqualTo(4.5);
            assertThat(response.starBreakdown().get("5")).isEqualTo(1L);
            assertThat(response.starBreakdown().get("4")).isEqualTo(1L);
            assertThat(response.recentReviews()).hasSize(2);
        }

        @Test
        @DisplayName("getInternalBreakdown returns safe defaults when no reviews exist")
        void testGetInternalBreakdown_Empty() {
            UUID courseId = UUID.randomUUID();
            when(courseReviewRepository.findByCourseIdAndIsDeletedFalseOrderByCreatedAtDesc(courseId))
                    .thenReturn(List.of());

            CourseRatingBreakdownResponse response = courseReviewService.getInternalBreakdown(courseId);

            assertThat(response.courseId()).isEqualTo(courseId);
            assertThat(response.totalReviews()).isEqualTo(0L);
            assertThat(response.ratingAvg()).isEqualTo(0.0);
            assertThat(response.recentReviews()).isEmpty();
        }
    }
}
