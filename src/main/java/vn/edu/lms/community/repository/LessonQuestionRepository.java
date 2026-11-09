package vn.edu.lms.community.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.edu.lms.community.domain.entity.LessonQuestion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LessonQuestionRepository extends JpaRepository<LessonQuestion, UUID> {

    List<LessonQuestion> findByLessonIdAndIsDeletedFalseOrderByIsPinnedDescCreatedAtDesc(UUID lessonId);

    List<LessonQuestion> findByCourseIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID courseId);

    Optional<LessonQuestion> findByIdAndIsDeletedFalse(UUID id);

    @Query("""
        SELECT q FROM LessonQuestion q
        WHERE q.lessonId = :lessonId
          AND q.isDeleted = false
          AND (:isResolved IS NULL OR q.isResolved = :isResolved)
          AND (:keyword IS NULL OR LOWER(q.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(q.content) LIKE LOWER(CONCAT('%', :keyword, '%')))
        ORDER BY q.isPinned DESC, q.createdAt DESC
    """)
    Page<LessonQuestion> findThreads(
            @Param("lessonId") UUID lessonId,
            @Param("isResolved") Boolean isResolved,
            @Param("keyword") String keyword,
            Pageable pageable
    );
}
