package vn.edu.lms.community.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.community.domain.entity.CourseReview;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CourseReviewRepository extends JpaRepository<CourseReview, UUID> {

    Optional<CourseReview> findByCourseIdAndStudentId(UUID courseId, UUID studentId);

    Optional<CourseReview> findByCourseIdAndStudentIdAndIsDeletedFalse(UUID courseId, UUID studentId);

    boolean existsByCourseIdAndStudentIdAndIsDeletedFalse(UUID courseId, UUID studentId);

    Page<CourseReview> findByCourseIdAndIsDeletedFalse(UUID courseId, Pageable pageable);

    Page<CourseReview> findByCourseIdAndRatingAndIsDeletedFalse(UUID courseId, Short rating, Pageable pageable);

    List<CourseReview> findByCourseIdAndIsDeletedFalse(UUID courseId);

    List<CourseReview> findByCourseIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID courseId);
}

