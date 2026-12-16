package vn.edu.lms.community.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import vn.edu.lms.community.domain.entity.LessonQuestion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LessonQuestionRepository extends JpaRepository<LessonQuestion, UUID>, JpaSpecificationExecutor<LessonQuestion> {

    List<LessonQuestion> findByLessonIdAndIsDeletedFalseOrderByIsPinnedDescCreatedAtDesc(UUID lessonId);

    List<LessonQuestion> findByCourseIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID courseId);

    Optional<LessonQuestion> findByIdAndIsDeletedFalse(UUID id);
}
