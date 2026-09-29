package vn.edu.lms.community.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.community.domain.entity.LessonQuestion;

import java.util.List;
import java.util.UUID;

@Repository
public interface LessonQuestionRepository extends JpaRepository<LessonQuestion, UUID> {
    List<LessonQuestion> findByLessonIdAndIsDeletedFalseOrderByIsPinnedDescCreatedAtDesc(UUID lessonId);
    List<LessonQuestion> findByCourseIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID courseId);
}
