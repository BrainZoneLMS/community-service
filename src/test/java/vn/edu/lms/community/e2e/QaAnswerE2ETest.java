package vn.edu.lms.community.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import vn.edu.lms.community.domain.entity.LessonQuestion;
import vn.edu.lms.community.domain.entity.QaAnswer;
import vn.edu.lms.community.domain.enums.AuthorRole;
import vn.edu.lms.community.repository.LessonQuestionRepository;
import vn.edu.lms.community.repository.OutboxEventRepository;
import vn.edu.lms.community.repository.QaAnswerRepository;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("Q&A Answer E2E Integration Tests (Endpoints #12 - #14)")
class QaAnswerE2ETest extends BaseE2ETest {

    @Autowired
    private LessonQuestionRepository questionRepository;

    @Autowired
    private QaAnswerRepository qaAnswerRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    private LessonQuestion createQuestionFixture() {
        return questionRepository.save(LessonQuestion.builder()
                .courseId(COURSE_ID)
                .lessonId(LESSON_ID)
                .studentId(STUDENT_ID)
                .title("Hỏi về RabbitMQ và Spring Cloud")
                .content("Nội dung câu hỏi chi tiết về RabbitMQ")
                .isPinned(false)
                .isResolved(false)
                .isDeleted(false)
                .build());
    }

    @Nested
    @DisplayName("12. POST /api/v1/qa/threads/{threadId}/answers")
    class PostAnswerTests {

        @Test
        @DisplayName("Đăng câu trả lời gốc thành công bởi Giảng viên và lưu Outbox Event")
        void testPostRootAnswer_ByInstructor_Success() throws Exception {
            LessonQuestion question = createQuestionFixture();

            String payload = """
                {
                    "parentId": null,
                    "content": "Chào em, em cấu hình host là rabbitmq nhé."
                }
                """;

            mockMvc.perform(post("/api/v1/qa/threads/{threadId}/answers", question.getId())
                            .header("X-User-Id", INSTRUCTOR_ID.toString())
                            .header("X-User-Roles", "ROLE_INSTRUCTOR")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.isInstructorAnswer").value(true))
                    .andExpect(jsonPath("$.data.authorRole").value("ROLE_INSTRUCTOR"))
                    .andExpect(jsonPath("$.data.content").value("Chào em, em cấu hình host là rabbitmq nhé."));

            boolean hasOutbox = outboxEventRepository.findAll().stream()
                    .anyMatch(e -> "QA_ANSWER_POSTED".equals(e.getEventType()));
            assertThat(hasOutbox).isTrue();
        }

        @Test
        @DisplayName("Học viên đăng phản hồi vào câu trả lời gốc thành công")
        void testPostReplyAnswer_ByStudent_Success() throws Exception {
            LessonQuestion question = createQuestionFixture();

            QaAnswer rootAnswer = qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(null)
                    .authorId(INSTRUCTOR_ID)
                    .authorRole(AuthorRole.ROLE_INSTRUCTOR)
                    .isInstructorAnswer(true)
                    .content("Câu trả lời gốc của giảng viên")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "parentId": "%s",
                    "content": "Dạ em cảm ơn thầy nhiều ạ!"
                }
                """.formatted(rootAnswer.getId());

            mockMvc.perform(post("/api/v1/qa/threads/{threadId}/answers", question.getId())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.parentId").value(rootAnswer.getId().toString()))
                    .andExpect(jsonPath("$.data.authorRole").value("ROLE_STUDENT"))
                    .andExpect(jsonPath("$.data.isInstructorAnswer").value(false));
        }

        @Test
        @DisplayName("Thất bại khi cố tình phản hồi vào câu trả lời cấp 2 (vượt quá độ sâu tối đa 2 cấp)")
        void testPostReplyAnswer_MaxDepthExceeded_Returns400() throws Exception {
            LessonQuestion question = createQuestionFixture();

            QaAnswer rootAnswer = qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(null)
                    .authorId(INSTRUCTOR_ID)
                    .authorRole(AuthorRole.ROLE_INSTRUCTOR)
                    .isInstructorAnswer(true)
                    .content("Cấp 1: Gốc")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            QaAnswer replyAnswer = qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(rootAnswer.getId())
                    .authorId(STUDENT_ID)
                    .authorRole(AuthorRole.ROLE_STUDENT)
                    .isInstructorAnswer(false)
                    .content("Cấp 2: Phản hồi con")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "parentId": "%s",
                    "content": "Cố tình phản hồi vào cấp 2 để tạo cấp 3"
                }
                """.formatted(replyAnswer.getId());

            mockMvc.perform(post("/api/v1/qa/threads/{threadId}/answers", question.getId())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Thất bại khi parentId không tồn tại trả về 404 Not Found")
        void testPostReplyAnswer_ParentNotFound_Returns404() throws Exception {
            LessonQuestion question = createQuestionFixture();

            String payload = """
                {
                    "parentId": "%s",
                    "content": "Phản hồi vào parentId ngẫu nhiên không có thật"
                }
                """.formatted(UUID.randomUUID());

            mockMvc.perform(post("/api/v1/qa/threads/{threadId}/answers", question.getId())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("13. PUT /api/v1/qa/answers/{answerId}")
    class UpdateAnswerTests {

        @Test
        @DisplayName("Tác giả cập nhật câu trả lời thành công")
        void testUpdateAnswer_Success() throws Exception {
            LessonQuestion question = createQuestionFixture();

            QaAnswer answer = qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(null)
                    .authorId(STUDENT_ID)
                    .authorRole(AuthorRole.ROLE_STUDENT)
                    .isInstructorAnswer(false)
                    .content("Nội dung ban đầu của học viên")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "content": "Nội dung câu trả lời đã cập nhật"
                }
                """;

            mockMvc.perform(put("/api/v1/qa/answers/{answerId}", answer.getId())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.isEdited").value(true))
                    .andExpect(jsonPath("$.data.content").value("Nội dung câu trả lời đã cập nhật"));
        }

        @Test
        @DisplayName("Người khác không phải tác giả cố tình sửa bị cấm 403 Forbidden")
        void testUpdateAnswer_Forbidden() throws Exception {
            LessonQuestion question = createQuestionFixture();

            QaAnswer answer = qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(null)
                    .authorId(STUDENT_ID)
                    .authorRole(AuthorRole.ROLE_STUDENT)
                    .isInstructorAnswer(false)
                    .content("Nội dung gốc của học viên")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            String payload = """
                {
                    "content": "Hacker cập nhật"
                }
                """;

            mockMvc.perform(put("/api/v1/qa/answers/{answerId}", answer.getId())
                            .header("X-User-Id", OTHER_STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("14. DELETE /api/v1/qa/answers/{answerId}")
    class DeleteAnswerTests {

        @Test
        @DisplayName("Tác giả xóa câu trả lời không có reply thành công")
        void testDeleteAnswer_Success() throws Exception {
            LessonQuestion question = createQuestionFixture();

            QaAnswer answer = qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(null)
                    .authorId(STUDENT_ID)
                    .authorRole(AuthorRole.ROLE_STUDENT)
                    .isInstructorAnswer(false)
                    .content("Câu trả lời đơn lẻ cần xóa")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(delete("/api/v1/qa/answers/{answerId}", answer.getId())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            QaAnswer reloaded = qaAnswerRepository.findById(answer.getId()).orElseThrow();
            assertThat(reloaded.getIsDeleted()).isTrue();
        }

        @Test
        @DisplayName("Tác giả xóa câu trả lời gốc có reply con: Xóa mềm bảo tồn cây thảo luận")
        void testDeleteAnswer_WithReplies_PreservesTree() throws Exception {
            LessonQuestion question = createQuestionFixture();

            QaAnswer rootAnswer = qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(null)
                    .authorId(INSTRUCTOR_ID)
                    .authorRole(AuthorRole.ROLE_INSTRUCTOR)
                    .isInstructorAnswer(true)
                    .content("Câu trả lời gốc của giảng viên có reply con")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(rootAnswer.getId())
                    .authorId(STUDENT_ID)
                    .authorRole(AuthorRole.ROLE_STUDENT)
                    .isInstructorAnswer(false)
                    .content("Phản hồi con của học viên")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(delete("/api/v1/qa/answers/{answerId}", rootAnswer.getId())
                            .header("X-User-Id", INSTRUCTOR_ID.toString())
                            .header("X-User-Roles", "ROLE_INSTRUCTOR")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            QaAnswer reloaded = qaAnswerRepository.findById(rootAnswer.getId()).orElseThrow();
            assertThat(reloaded.getIsDeleted()).isTrue();
            assertThat(reloaded.getContent()).isEqualTo("[Bình luận này đã bị xóa bởi tác giả]");
        }

        @Test
        @DisplayName("Admin xóa câu trả lời thành công")
        void testDeleteAnswer_ByAdmin_Success() throws Exception {
            LessonQuestion question = createQuestionFixture();

            QaAnswer answer = qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(null)
                    .authorId(STUDENT_ID)
                    .authorRole(AuthorRole.ROLE_STUDENT)
                    .isInstructorAnswer(false)
                    .content("Bình luận vi phạm")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(delete("/api/v1/qa/answers/{answerId}", answer.getId())
                            .header("X-User-Id", ADMIN_ID.toString())
                            .header("X-User-Roles", "ROLE_ADMIN")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Người khác cố tình xóa câu trả lời bị cấm 403 Forbidden")
        void testDeleteAnswer_Forbidden() throws Exception {
            LessonQuestion question = createQuestionFixture();

            QaAnswer answer = qaAnswerRepository.save(QaAnswer.builder()
                    .threadId(question.getId())
                    .parentId(null)
                    .authorId(STUDENT_ID)
                    .authorRole(AuthorRole.ROLE_STUDENT)
                    .isInstructorAnswer(false)
                    .content("Bình luận của học viên")
                    .isEdited(false)
                    .isDeleted(false)
                    .build());

            mockMvc.perform(delete("/api/v1/qa/answers/{answerId}", answer.getId())
                            .header("X-User-Id", OTHER_STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }
    }
}
