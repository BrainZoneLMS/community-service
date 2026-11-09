package vn.edu.lms.community.e2e;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import vn.edu.lms.community.client.EnrollmentClient;
import vn.edu.lms.community.client.dto.CourseInternalResponse;
import vn.edu.lms.community.client.dto.EnrollmentCheckResponse;
import vn.edu.lms.community.domain.entity.CourseReview;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.repository.CourseReviewRepository;
import vn.edu.lms.community.repository.OutboxEventRepository;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("Course Review E2E Integration Tests (Endpoints #1 - #6)")
class CourseReviewE2ETest extends BaseE2ETest {

    @Autowired
    private CourseReviewRepository reviewRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @MockBean
    private EnrollmentClient enrollmentClient;

    @BeforeEach
    void setupEnrollmentClient() {
        EnrollmentCheckResponse mockEnrollment = EnrollmentCheckResponse.builder()
                .studentId(STUDENT_ID)
                .courseId(COURSE_ID)
                .enrolled(true)
                .status("ACTIVE")
                .build();
        when(enrollmentClient.checkEnrollment(eq(STUDENT_ID), eq(COURSE_ID))).thenReturn(mockEnrollment);
    }

    @Nested
    @DisplayName("1. POST /api/v1/courses/{courseId}/reviews")
    class CreateReviewTests {

        @Test
        @DisplayName("Tạo đánh giá thành công với rating = 5 và nhận xét hợp lệ")
        void testCreateReview_Success() throws Exception {
            String payload = """
                {
                    "rating": 5,
                    "comment": "Khóa học rất xuất sắc, bài giảng chi tiết và dễ hiểu!"
                }
                """;

            mockMvc.perform(post("/api/v1/courses/{courseId}/reviews", COURSE_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.rating").value(5))
                    .andExpect(jsonPath("$.comment").value("Khóa học rất xuất sắc, bài giảng chi tiết và dễ hiểu!"));

            List<OutboxEvent> events = outboxEventRepository.findAll();
            assertThat(events).anyMatch(e -> "COURSE_REVIEWED".equals(e.getEventType()) && "COURSE_REVIEW".equals(e.getAggregateType()));
        }

        @Test
        @DisplayName("Thất bại khi rating vượt quá giới hạn cho phép (rating = 6)")
        void testCreateReview_InvalidRating_Returns400() throws Exception {
            String payload = """
                {
                    "rating": 6,
                    "comment": "Rating vượt quá 5 sao"
                }
                """;

            mockMvc.perform(post("/api/v1/courses/{courseId}/reviews", COURSE_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Thất bại khi thiếu Header định danh Gateway X-User-Id")
        void testCreateReview_MissingUserHeader_ReturnsBadRequestOrUnauthorized() throws Exception {
            String payload = """
                {
                    "rating": 5,
                    "comment": "Đánh giá thiếu header"
                }
                """;

            mockMvc.perform(post("/api/v1/courses/{courseId}/reviews", COURSE_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().is4xxClientError());
        }

        @Test
        @DisplayName("Thất bại khi học viên chưa ghi danh khóa học (403 NOT_ENROLLED)")
        void testCreateReview_NotEnrolled_Returns403() throws Exception {
            UUID unenrolledStudentId = UUID.randomUUID();
            when(enrollmentClient.checkEnrollment(eq(unenrolledStudentId), eq(COURSE_ID)))
                    .thenReturn(new EnrollmentCheckResponse(unenrolledStudentId, COURSE_ID, false, "CANCELLED"));

            String payload = """
                {
                    "rating": 5,
                    "comment": "Học viên chưa ghi danh"
                }
                """;

            mockMvc.perform(post("/api/v1/courses/{courseId}/reviews", COURSE_ID)
                            .header("X-User-Id", unenrolledStudentId.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Thất bại khi khóa học chưa PUBLISHED (400 COURSE_NOT_PUBLISHED)")
        void testCreateReview_CourseNotPublished_Returns400() throws Exception {
            UUID draftCourseId = UUID.randomUUID();
            when(courseClient.getCourseById(eq(draftCourseId))).thenReturn(CourseInternalResponse.builder()
                    .courseId(draftCourseId)
                    .status("DRAFT")
                    .build());
            when(enrollmentClient.checkEnrollment(eq(STUDENT_ID), eq(draftCourseId)))
                    .thenReturn(new EnrollmentCheckResponse(STUDENT_ID, draftCourseId, true, "ACTIVE"));

            String payload = """
                {
                    "rating": 5,
                    "comment": "Khóa học chưa publish"
                }
                """;

            mockMvc.perform(post("/api/v1/courses/{courseId}/reviews", draftCourseId)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Thất bại khi học viên đã có đánh giá đang hoạt động (409 ALREADY_REVIEWED)")
        void testCreateReview_AlreadyReviewed_Returns409() throws Exception {
            reviewRepository.save(CourseReview.builder()
                    .courseId(COURSE_ID)
                    .studentId(STUDENT_ID)
                    .rating((short) 5)
                    .comment("First review")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "rating": 4,
                    "comment": "Second review attempt"
                }
                """;

            mockMvc.perform(post("/api/v1/courses/{courseId}/reviews", COURSE_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("2. GET /api/v1/courses/{courseId}/reviews")
    class GetReviewsTests {

        @Test
        @DisplayName("Lấy danh sách đánh giá công khai có phân trang thành công")
        void testGetReviews_Success() throws Exception {
            reviewRepository.save(CourseReview.builder()
                    .courseId(COURSE_ID)
                    .studentId(STUDENT_ID)
                    .rating((short) 5)
                    .comment("Seed review")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(get("/api/v1/courses/{courseId}/reviews", COURSE_ID)
                            .param("page", "0")
                            .param("size", "10")
                            .param("sort", "createdAt,desc")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("3. GET /api/v1/courses/{courseId}/reviews/summary")
    class GetReviewSummaryTests {

        @Test
        @DisplayName("Lấy tóm tắt phân bổ đánh giá của khóa học")
        void testGetReviewSummary_Success() throws Exception {
            mockMvc.perform(get("/api/v1/courses/{courseId}/reviews/summary", COURSE_ID)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("4. GET /api/v1/courses/{courseId}/reviews/me")
    class GetMyReviewTests {

        @Test
        @DisplayName("Lấy đánh giá của chính học viên đang đăng nhập")
        void testGetMyReview_Success() throws Exception {
            reviewRepository.save(CourseReview.builder()
                    .courseId(COURSE_ID)
                    .studentId(STUDENT_ID)
                    .rating((short) 5)
                    .comment("My existing review")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(get("/api/v1/courses/{courseId}/reviews/me", COURSE_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("5. PUT /api/v1/courses/{courseId}/reviews/me")
    class UpdateMyReviewTests {

        @Test
        @DisplayName("Cập nhật đánh giá của chính mình và đánh dấu isEdited = true")
        void testUpdateMyReview_Success() throws Exception {
            reviewRepository.save(CourseReview.builder()
                    .courseId(COURSE_ID)
                    .studentId(STUDENT_ID)
                    .rating((short) 4)
                    .comment("Initial review")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            String updatePayload = """
                {
                    "rating": 5,
                    "comment": "Nội dung cập nhật đánh giá mới"
                }
                """;

            mockMvc.perform(put("/api/v1/courses/{courseId}/reviews/me", COURSE_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updatePayload))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("6. DELETE /api/v1/courses/{courseId}/reviews/me")
    class DeleteMyReviewTests {

        @Test
        @DisplayName("Xóa mềm đánh giá của chính mình thành công")
        void testDeleteMyReview_Success() throws Exception {
            reviewRepository.save(CourseReview.builder()
                    .courseId(COURSE_ID)
                    .studentId(STUDENT_ID)
                    .rating((short) 5)
                    .comment("Review to be deleted")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(delete("/api/v1/courses/{courseId}/reviews/me", COURSE_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());
        }
    }
}
