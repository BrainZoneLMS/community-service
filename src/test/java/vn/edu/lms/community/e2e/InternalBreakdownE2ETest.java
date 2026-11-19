package vn.edu.lms.community.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import vn.edu.lms.community.domain.entity.CourseReview;
import vn.edu.lms.community.repository.CourseReviewRepository;

import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Internal Review Breakdown E2E Integration Tests (Endpoint #22)")
class InternalBreakdownE2ETest extends BaseE2ETest {

    @Autowired
    private CourseReviewRepository reviewRepository;

    @Nested
    @DisplayName("22. GET /internal/reviews/courses/{courseId}/breakdown")
    class GetCourseBreakdownTests {

        @Test
        @DisplayName("Lấy thống kê đánh giá nội bộ cho BFF theo courseId thành công")
        void testGetCourseBreakdown_Success() throws Exception {
            reviewRepository.save(CourseReview.builder()
                    .courseId(COURSE_ID)
                    .studentId(STUDENT_ID)
                    .rating((short) 5)
                    .comment("Internal seed review")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(get("/internal/reviews/courses/{courseId}/breakdown", COURSE_ID)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().is2xxSuccessful())
                    .andExpect(jsonPath("$.courseId").value(COURSE_ID.toString()))
                    .andExpect(jsonPath("$.totalReviews", is(1)))
                    .andExpect(jsonPath("$.ratingAvg", is(5.0)))
                    .andExpect(jsonPath("$.starBreakdown.5", is(1)));
        }

        @Test
        @DisplayName("CourseId không tồn tại hoặc chưa có review không gây lỗi chia cho 0")
        void testGetCourseBreakdown_EmptyCourse_SafeDefaults() throws Exception {
            UUID emptyCourseId = UUID.randomUUID();
            mockMvc.perform(get("/internal/reviews/courses/{courseId}/breakdown", emptyCourseId)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.courseId").value(emptyCourseId.toString()))
                    .andExpect(jsonPath("$.totalReviews", is(0)))
                    .andExpect(jsonPath("$.ratingAvg", is(0.0)));
        }
    }
}
