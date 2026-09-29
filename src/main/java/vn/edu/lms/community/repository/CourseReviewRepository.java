package vn.edu.lms.community.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.community.domain.entity.CourseReview;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CourseReviewRepository extends JpaRepository<CourseReview, UUID> {
    Optional<CourseReview> findByCourseIdAndStudentIdAndIsDeletedFalse(UUID courseId, UUID studentId);
    List<CourseReview> findByCourseIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID courseId);
}
