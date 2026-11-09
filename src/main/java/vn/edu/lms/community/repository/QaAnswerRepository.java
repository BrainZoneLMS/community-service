package vn.edu.lms.community.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.community.domain.entity.QaAnswer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface QaAnswerRepository extends JpaRepository<QaAnswer, UUID> {

    List<QaAnswer> findByThreadIdOrderByCreatedAtAsc(UUID threadId);

    List<QaAnswer> findByThreadIdAndIsDeletedFalseOrderByCreatedAtAsc(UUID threadId);

    int countByThreadIdAndIsDeletedFalse(UUID threadId);

    boolean existsByThreadIdAndIsDeletedFalse(UUID threadId);

    boolean existsByParentIdAndIsDeletedFalse(UUID parentId);

    List<QaAnswer> findByParentIdAndIsDeletedFalseOrderByCreatedAtAsc(UUID parentId);

    Optional<QaAnswer> findByIdAndIsDeletedFalse(UUID id);
}
