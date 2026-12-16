package vn.edu.lms.community.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import vn.edu.lms.community.client.dto.CourseInternalResponse;
import vn.edu.lms.community.domain.entity.LessonQuestion;
import vn.edu.lms.community.domain.entity.QaAnswer;
import vn.edu.lms.community.domain.enums.AuthorRole;
import vn.edu.lms.community.repository.LessonQuestionRepository;
import vn.edu.lms.community.repository.OutboxEventRepository;
import vn.edu.lms.community.repository.QaAnswerRepository;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("Lesson Q&A Thread E2E Integration Tests (Endpoints #7 - #11, #15, #16)")
class LessonQaThreadE2ETest extends BaseE2ETest {

    @Autowired
    private LessonQuestionRepository questionRepository;

    @Autowired
    private QaAnswerRepository qaAnswerRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Nested
    @DisplayName("7. POST /api/v1/lessons/{lessonId}/qa/threads")
    class CreateQaThreadTests {

        @Test
        @DisplayName("Tạo câu hỏi thảo luận mới dưới bài học thành công và ghi nhận Outbox Event")
        void testCreateThread_Success() throws Exception {
            String payload = """
                {
                    "courseId": "%s",
                    "title": "Lỗi kết nối RabbitMQ khi chạy Docker Compose",
                    "content": "Thầy cho em hỏi tại sao container báo lỗi connection refused ở port 5672?",
                    "videoTimestampSeconds": 165
                }
                """.formatted(COURSE_ID);

            mockMvc.perform(post("/api/v1/lessons/{lessonId}/qa/threads", LESSON_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.title").value("Lỗi kết nối RabbitMQ khi chạy Docker Compose"))
                    .andExpect(jsonPath("$.data.videoTimestampSeconds").value(165));

            boolean hasOutbox = outboxEventRepository.findAll().stream()
                    .anyMatch(e -> "QA_QUESTION_POSTED".equals(e.getEventType()));
            assertThat(hasOutbox).isTrue();
        }

        @Test
        @DisplayName("Thất bại khi tiêu đề câu hỏi để trống")
        void testCreateThread_BlankTitle_Returns400() throws Exception {
            String payload = """
                {
                    "courseId": "%s",
                    "title": "",
                    "content": "Nội dung hợp lệ nhưng tiêu đề rỗng",
                    "videoTimestampSeconds": 10
                }
                """.formatted(COURSE_ID);

            mockMvc.perform(post("/api/v1/lessons/{lessonId}/qa/threads", LESSON_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Thất bại khi videoTimestampSeconds âm trả về 400 Bad Request")
        void testCreateThread_NegativeTimestamp_Returns400() throws Exception {
            String payload = """
                {
                    "courseId": "%s",
                    "title": "Tiêu đề hợp lệ cho câu hỏi",
                    "content": "Nội dung câu hỏi thảo luận",
                    "videoTimestampSeconds": -5
                }
                """.formatted(COURSE_ID);

            mockMvc.perform(post("/api/v1/lessons/{lessonId}/qa/threads", LESSON_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Thất bại khi khóa học chưa được phát hành trả về 403 Forbidden")
        void testCreateThread_CourseNotPublished_ReturnsForbidden() throws Exception {
            UUID draftCourseId = UUID.randomUUID();
            CourseInternalResponse draftCourse = new CourseInternalResponse(
                    draftCourseId,
                    INSTRUCTOR_ID,
                    UUID.randomUUID(),
                    "Khóa học Draft",
                    "khoa-hoc-draft",
                    BigDecimal.ZERO,
                    true,
                    "BEGINNER",
                    "SELF_PACED",
                    "DRAFT",
                    1, 1, 100, BigDecimal.ZERO, 0
            );
            when(courseClient.getCourseById(eq(draftCourseId))).thenReturn(draftCourse);

            String payload = """
                {
                    "courseId": "%s",
                    "title": "Tiêu đề thảo luận cho khóa draft",
                    "content": "Nội dung câu hỏi hợp lệ",
                    "videoTimestampSeconds": 10
                }
                """.formatted(draftCourseId);

            mockMvc.perform(post("/api/v1/lessons/{lessonId}/qa/threads", LESSON_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("8. GET /api/v1/lessons/{lessonId}/qa/threads")
    class GetLessonThreadsTests {

        @Test
        @DisplayName("Lấy danh sách câu hỏi thảo luận theo bài học có phân trang")
        void testGetLessonThreads_Success() throws Exception {
            questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi thảo luận bài học")
                    .content("Nội dung chi tiết câu hỏi thảo luận")
                    .videoTimestampSeconds(60)
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(get("/api/v1/lessons/{lessonId}/qa/threads", LESSON_ID)
                            .param("page", "0")
                            .param("size", "10")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.content").isArray());
        }

        @Test
        @DisplayName("Lọc danh sách câu hỏi theo isResolved và keyword chính xác")
        void testGetLessonThreads_WithFilters_ReturnsMatchingThreads() throws Exception {
            questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Lỗi Docker Compose PostgreSQL")
                    .content("Cấu hình port 5434")
                    .isPinned(false)
                    .isResolved(true)
                    .isDeleted(false)
                    .build());

            questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi khác chưa giải quyết")
                    .content("Không liên quan")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(get("/api/v1/lessons/{lessonId}/qa/threads", LESSON_ID)
                            .param("isResolved", "true")
                            .param("keyword", "docker")
                            .param("page", "0")
                            .param("size", "20")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.content", org.hamcrest.Matchers.hasSize(1)))
                    .andExpect(jsonPath("$.data.content[0].title").value("Lỗi Docker Compose PostgreSQL"));
        }
    }

    @Nested
    @DisplayName("9. GET /api/v1/qa/threads/{threadId}")
    class GetThreadDetailTests {

        @Test
        @DisplayName("Lấy chi tiết câu hỏi và cấu trúc trả lời lồng nhau thành công")
        void testGetThreadDetail_Success() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi chi tiết")
                    .content("Nội dung câu hỏi chi tiết")
                    .videoTimestampSeconds(120)
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(get("/api/v1/qa/threads/{threadId}", question.getId())
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.id").value(question.getId().toString()))
                    .andExpect(jsonPath("$.data.answers").isArray());
        }

        @Test
        @DisplayName("Truy vấn ID không tồn tại trả về 404 Not Found")
        void testGetThreadDetail_NotFound() throws Exception {
            mockMvc.perform(get("/api/v1/qa/threads/{threadId}", UUID.randomUUID())
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("10. PUT /api/v1/qa/threads/{threadId}")
    class UpdateThreadTests {

        @Test
        @DisplayName("Tác giả cập nhật câu hỏi thành công")
        void testUpdateThread_ByAuthor_Success() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Tiêu đề ban đầu")
                    .content("Nội dung ban đầu")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "title": "Tiêu đề đã được cập nhật",
                    "content": "Nội dung câu hỏi đã được sửa đổi"
                }
                """;

            mockMvc.perform(put("/api/v1/qa/threads/{threadId}", question.getId())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.isEdited").value(true))
                    .andExpect(jsonPath("$.data.title").value("Tiêu đề đã được cập nhật"));
        }

        @Test
        @DisplayName("Người khác cố tình sửa câu hỏi bị trả về 403 Forbidden")
        void testUpdateThread_ByOtherStudent_ReturnsForbidden() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Tiêu đề tác giả")
                    .content("Nội dung tác giả")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "title": "Tiêu đề bị chiếm quyền",
                    "content": "Nội dung hack"
                }
                """;

            mockMvc.perform(put("/api/v1/qa/threads/{threadId}", question.getId())
                            .header("X-User-Id", OTHER_STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("11. DELETE /api/v1/qa/threads/{threadId}")
    class DeleteThreadTests {

        @Test
        @DisplayName("Tác giả xóa câu hỏi không có câu trả lời thành công")
        void testDeleteThread_ByAuthor_Success() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi cần xóa")
                    .content("Nội dung cần xóa")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(delete("/api/v1/qa/threads/{threadId}", question.getId())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            LessonQuestion reloaded = questionRepository.findById(question.getId()).orElseThrow();
            assertThat(reloaded.getIsDeleted()).isTrue();
        }

        @Test
        @DisplayName("Tác giả xóa câu hỏi đã có câu trả lời: Xóa mềm bảo tồn tính liên tục")
        void testDeleteThread_WithAnswers_PreservesContinuity() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi có phản hồi")
                    .content("Nội dung câu hỏi")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(null)
                    .authorId(INSTRUCTOR_ID)
                    .authorRole(AuthorRole.ROLE_INSTRUCTOR)
                    .isInstructorAnswer(true)
                    .content("Câu trả lời của giảng viên")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(delete("/api/v1/qa/threads/{threadId}", question.getId())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            LessonQuestion reloaded = questionRepository.findById(question.getId()).orElseThrow();
            assertThat(reloaded.getIsDeleted()).isTrue();
            assertThat(reloaded.getTitle()).isEqualTo("[Bình luận này đã bị xóa bởi tác giả]");
            assertThat(reloaded.getContent()).isEqualTo("[Bình luận này đã bị xóa bởi tác giả]");
        }

        @Test
        @DisplayName("Admin xóa câu hỏi thành công")
        void testDeleteThread_ByAdmin_Success() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi vi phạm quy tắc")
                    .content("Nội dung spam")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(delete("/api/v1/qa/threads/{threadId}", question.getId())
                            .header("X-User-Id", ADMIN_ID.toString())
                            .header("X-User-Roles", "ROLE_ADMIN"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Học viên khác cố tình xóa câu hỏi bị 403 Forbidden")
        void testDeleteThread_ByOtherStudent_ReturnsForbidden() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi của học viên")
                    .content("Nội dung")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(delete("/api/v1/qa/threads/{threadId}", question.getId())
                            .header("X-User-Id", OTHER_STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT"))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("15. PATCH /api/v1/instructor/qa/threads/{threadId}/pin")
    class PinThreadTests {

        @Test
        @DisplayName("Giảng viên ghim/bỏ ghim câu hỏi thành công")
        void testPinThread_ByInstructor_Success() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi để ghim")
                    .content("Nội dung câu hỏi")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "isPinned": true
                }
                """;

            mockMvc.perform(patch("/api/v1/instructor/qa/threads/{threadId}/pin", question.getId())
                            .header("X-User-Id", INSTRUCTOR_ID.toString())
                            .header("X-User-Roles", "ROLE_INSTRUCTOR")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.isPinned").value(true));
        }

        @Test
        @DisplayName("Học viên cố tình gọi endpoint ghim trả về 403 Forbidden")
        void testPinThread_ByStudent_ReturnsForbidden() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi")
                    .content("Nội dung")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "isPinned": true
                }
                """;

            mockMvc.perform(patch("/api/v1/instructor/qa/threads/{threadId}/pin", question.getId())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("16. PATCH /api/v1/qa/threads/{threadId}/resolve")
    class ResolveThreadTests {

        @Test
        @DisplayName("Tác giả đánh dấu câu hỏi đã giải quyết thành công")
        void testResolveThread_Success() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi cần giải quyết")
                    .content("Nội dung cần giải quyết")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "isResolved": true
                }
                """;

            mockMvc.perform(patch("/api/v1/qa/threads/{threadId}/resolve", question.getId())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.isResolved").value(true));
        }

        @Test
        @DisplayName("Giảng viên khóa học giải quyết câu hỏi thành công")
        void testResolveThread_ByInstructor_Success() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi cần giải quyết")
                    .content("Nội dung cần giải quyết")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "isResolved": true
                }
                """;

            mockMvc.perform(patch("/api/v1/qa/threads/{threadId}/resolve", question.getId())
                            .header("X-User-Id", INSTRUCTOR_ID.toString())
                            .header("X-User-Roles", "ROLE_INSTRUCTOR")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.isResolved").value(true));
        }

        @Test
        @DisplayName("Học viên khác không phải tác giả cố giải quyết câu hỏi bị 403 Forbidden")
        void testResolveThread_ByOtherStudent_ReturnsForbidden() throws Exception {
            LessonQuestion question = questionRepository.save(LessonQuestion.builder()
                    .courseId(COURSE_ID)
                    .lessonId(LESSON_ID)
                    .studentId(STUDENT_ID)
                    .title("Câu hỏi của tác giả")
                    .content("Nội dung")
                    .isPinned(false)
                    .isResolved(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "isResolved": true
                }
                """;

            mockMvc.perform(patch("/api/v1/qa/threads/{threadId}/resolve", question.getId())
                            .header("X-User-Id", OTHER_STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }
    }
}
