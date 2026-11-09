package vn.edu.lms.community.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.domain.enums.OutboxStatus;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Repository for managing transactional outbox events (ADR-002).
 */
@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Polls the oldest 50 outbox events with the specified status in FIFO order.
     * Directly benefits from partial index:
     * CREATE INDEX idx_outbox_events_pending ON outbox_events (created_at ASC) WHERE status = 'PENDING';
     *
     * @param status the target status (typically OutboxStatus.PENDING)
     * @return list of up to 50 matching outbox events
     */
    List<OutboxEvent> findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus status);

    /**
     * Polls the oldest 50 outbox events matching any of the specified statuses.
     * Useful for retry workers querying both PENDING and retryable FAILED events.
     *
     * @param statuses collection of outbox statuses
     * @return list of up to 50 matching outbox events
     */
    List<OutboxEvent> findTop50ByStatusInOrderByCreatedAtAsc(Collection<OutboxStatus> statuses);

    /**
     * Flexible paginated lookup by outbox status.
     *
     * @param status target status
     * @param pageable pagination parameters
     * @return list of matching events
     */
    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(OutboxStatus status, Pageable pageable);
}
