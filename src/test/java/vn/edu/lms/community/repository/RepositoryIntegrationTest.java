package vn.edu.lms.community.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.community.client.CourseClient;
import vn.edu.lms.community.domain.entity.CourseReview;
import vn.edu.lms.community.domain.entity.LessonQuestion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RepositoryIntegrationTest {

    @MockBean
    private CourseClient courseClient;

    @Autowired
    private CourseReviewRepository courseReviewRepository;

    @Autowired
    private LessonQuestionRepository lessonQuestionRepository;

    @Test
    @DisplayName("Kiểm tra lưu và truy vấn CourseReview (bảng reviews)")
    void testCourseReviewRepository_SaveAndFind() {
        UUID courseId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        CourseReview review = CourseReview.builder()
                .courseId(courseId)
                .studentId(studentId)
                .rating((short) 5)
                .comment("Khóa học microservices rất trực quan và thực tế!")
                .isEdited(false)
                .isDeleted(false)
                .build();

        CourseReview saved = courseReviewRepository.save(review);
        assertThat(saved.getId()).isNotNull();

        Optional<CourseReview> found = courseReviewRepository.findByCourseIdAndStudentIdAndIsDeletedFalse(courseId, studentId);
        assertThat(found).isPresent();
        assertThat(found.get().getRating()).isEqualTo((short) 5);
        assertThat(found.get().getComment()).isEqualTo("Khóa học microservices rất trực quan và thực tế!");
    }

    @Test
    @DisplayName("Kiểm tra lưu và truy vấn LessonQuestion (bảng qa_threads)")
    void testLessonQuestionRepository_SaveAndFind() {
        UUID courseId = UUID.randomUUID();
        UUID lessonId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        LessonQuestion question = LessonQuestion.builder()
                .courseId(courseId)
                .lessonId(lessonId)
                .studentId(studentId)
                .title("Lỗi khi kết nối Feign Client?")
                .content("Cho em hỏi cách cấu hình Feign timeout và fallback trong Spring Cloud?")
                .videoTimestampSeconds(125)
                .isPinned(true)
                .isResolved(false)
                .isDeleted(false)
                .build();

        LessonQuestion saved = lessonQuestionRepository.save(question);
        assertThat(saved.getId()).isNotNull();

        List<LessonQuestion> questions = lessonQuestionRepository.findByLessonIdAndIsDeletedFalseOrderByIsPinnedDescCreatedAtDesc(lessonId);
        assertThat(questions).hasSize(1);
        assertThat(questions.get(0).getTitle()).isEqualTo("Lỗi khi kết nối Feign Client?");
        assertThat(questions.get(0).getIsPinned()).isTrue();
    }
}
