package vn.edu.lms.community.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.domain.enums.OutboxStatus;
import vn.edu.lms.community.repository.OutboxEventRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ObjectProvider<RabbitTemplate> rabbitTemplateProvider;

    @Mock
    private RabbitTemplate rabbitTemplate;

    private OutboxPublisherService publisherService;

    @BeforeEach
    void setUp() {
        publisherService = new OutboxPublisherService(outboxEventRepository, rabbitTemplateProvider);
        publisherService.setExchangeName("lms.events");
    }

    @Test
    @DisplayName("OutboxPublisher: Scan PENDING events, publish to RabbitMQ, and update status to SENT")
    void publishPendingEvents_Success() {
        OutboxEvent event = OutboxEvent.builder()
                .id(UUID.randomUUID())
                .aggregateType("COURSE_REVIEW")
                .aggregateId(UUID.randomUUID())
                .eventType("COURSE_REVIEWED")
                .payload("{\"reviewId\":\"7b1deb4d\"}")
                .status(OutboxStatus.PENDING)
                .createdAt(OffsetDateTime.now())
                .build();

        when(outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(event));
        when(rabbitTemplateProvider.getIfAvailable()).thenReturn(rabbitTemplate);

        int count = publisherService.publishPendingEvents();

        assertThat(count).isEqualTo(1);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(event.getProcessedAt()).isNotNull();

        verify(rabbitTemplate).convertAndSend(eq("lms.events"), eq("community.review.posted"), eq("{\"reviewId\":\"7b1deb4d\"}"));
        verify(outboxEventRepository).save(event);
    }

    @Test
    @DisplayName("OutboxPublisher: RabbitMQ error throws exception and updates status to FAILED")
    void publishPendingEvents_Failure_SetsStatusFailed() {
        OutboxEvent event = OutboxEvent.builder()
                .id(UUID.randomUUID())
                .aggregateType("QA_THREAD")
                .aggregateId(UUID.randomUUID())
                .eventType("QA_QUESTION_POSTED")
                .payload("{\"threadId\":\"8a1deb4d\"}")
                .status(OutboxStatus.PENDING)
                .createdAt(OffsetDateTime.now())
                .build();

        when(outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(event));
        when(rabbitTemplateProvider.getIfAvailable()).thenReturn(rabbitTemplate);
        doThrow(new AmqpException("Connection refused to RabbitMQ"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));

        int count = publisherService.publishPendingEvents();

        assertThat(count).isEqualTo(0);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        verify(outboxEventRepository).save(event);
    }

    @Test
    @DisplayName("OutboxPublisher: Empty queue does not publish and returns 0")
    void publishPendingEvents_EmptyQueue_ReturnsZero() {
        when(outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of());

        int count = publisherService.publishPendingEvents();

        assertThat(count).isEqualTo(0);
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    @DisplayName("OutboxPublisher: No RabbitTemplate bean (offline mode) marks event as SENT safely")
    void publishPendingEvents_OfflineMode_MarksSent() {
        OutboxEvent event = OutboxEvent.builder()
                .id(UUID.randomUUID())
                .aggregateType("COURSE_ANNOUNCEMENT")
                .aggregateId(UUID.randomUUID())
                .eventType("ANNOUNCEMENT_POSTED")
                .payload("{\"announcementId\":\"123\"}")
                .status(OutboxStatus.PENDING)
                .createdAt(OffsetDateTime.now())
                .build();

        when(outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(event));
        when(rabbitTemplateProvider.getIfAvailable()).thenReturn(null);

        int count = publisherService.publishPendingEvents();

        assertThat(count).isEqualTo(1);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(event.getProcessedAt()).isNotNull();
        verify(outboxEventRepository).save(event);
    }

    @Test
    @DisplayName("OutboxPublisher: Resolves routing keys accurately for all domain events")
    void resolveRoutingKey_StandardMapping() {
        assertThat(publisherService.resolveRoutingKey("COURSE_REVIEWED")).isEqualTo("community.review.posted");
        assertThat(publisherService.resolveRoutingKey("REVIEW_CREATED")).isEqualTo("community.review.posted");
        assertThat(publisherService.resolveRoutingKey("QA_QUESTION_POSTED")).isEqualTo("community.qa.question_posted");
        assertThat(publisherService.resolveRoutingKey("QUESTION_CREATED")).isEqualTo("community.qa.question_posted");
        assertThat(publisherService.resolveRoutingKey("QA_ANSWER_POSTED")).isEqualTo("community.qa.answer_posted");
        assertThat(publisherService.resolveRoutingKey("ANSWER_CREATED")).isEqualTo("community.qa.answer_posted");
        assertThat(publisherService.resolveRoutingKey("ANNOUNCEMENT_POSTED")).isEqualTo("community.announcement.posted");
        assertThat(publisherService.resolveRoutingKey("ANNOUNCEMENT_CREATED")).isEqualTo("community.announcement.posted");
        assertThat(publisherService.resolveRoutingKey("CUSTOM_EVENT")).isEqualTo("community.custom.event");
        assertThat(publisherService.resolveRoutingKey(null)).isEqualTo("community.unknown");
    }
}
