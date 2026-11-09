package vn.edu.lms.community.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.community.domain.entity.ConsumedEvent;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository for managing consumed event records to guarantee idempotent message handling (ADR-001).
 */
@Repository
public interface ConsumedEventRepository extends JpaRepository<ConsumedEvent, UUID> {

    /**
     * Checks whether an event has already been consumed.
     *
     * @param eventId the UUID of the incoming message envelope
     * @return true if already processed, false otherwise
     */
    boolean existsByEventId(UUID eventId);

    /**
     * Finds consumed event by its eventId.
     *
     * @param eventId the event UUID
     * @return Optional containing the record if found
     */
    Optional<ConsumedEvent> findByEventId(UUID eventId);
}
