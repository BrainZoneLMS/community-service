package vn.edu.lms.community.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.community.domain.entity.Announcement;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {

    Page<Announcement> findByCourseIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID courseId, Pageable pageable);

    Optional<Announcement> findByIdAndCourseIdAndIsDeletedFalse(UUID id, UUID courseId);

    Optional<Announcement> findByIdAndIsDeletedFalse(UUID id);
}
