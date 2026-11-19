package vn.edu.lms.community.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.domain.enums.OutboxStatus;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class OutboxEventRepositoryTest {

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Test
    @DisplayName("Repository: findTop50ByStatusOrderByCreatedAtAsc returns PENDING records in FIFO order")
    void testFindTop50PendingFifo() {
        OutboxEvent event1 = OutboxEvent.builder()
                .aggregateType("COURSE_REVIEW")
                .aggregateId(UUID.randomUUID())
                .eventType("COURSE_REVIEWED")
                .payload("{\"test\":1}")
                .status(OutboxStatus.PENDING)
                .build();

        OutboxEvent event2 = OutboxEvent.builder()
                .aggregateType("QA_THREAD")
                .aggregateId(UUID.randomUUID())
                .eventType("QA_QUESTION_POSTED")
                .payload("{\"test\":2}")
                .status(OutboxStatus.PENDING)
                .build();

        OutboxEvent event3 = OutboxEvent.builder()
                .aggregateType("COURSE_REVIEW")
                .aggregateId(UUID.randomUUID())
                .eventType("COURSE_REVIEWED")
                .payload("{\"test\":3}")
                .status(OutboxStatus.SENT)
                .build();

        outboxEventRepository.saveAll(List.of(event1, event2, event3));

        List<OutboxEvent> pending = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);

        assertThat(pending).hasSize(2);
        assertThat(pending.get(0).getEventType()).isEqualTo("COURSE_REVIEWED");
        assertThat(pending.get(1).getEventType()).isEqualTo("QA_QUESTION_POSTED");
    }
}
