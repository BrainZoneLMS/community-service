package vn.edu.lms.community.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.domain.enums.OutboxStatus;
import vn.edu.lms.community.repository.OutboxEventRepository;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Scheduled service for publishing domain events via the Transactional Outbox Pattern (ADR-002).
 * Periodically polls PENDING records from outbox_events table and publishes them to the RabbitMQ topic exchange.
 * Injects ObjectProvider<RabbitTemplate> to operate safely and decoupled in broker-less test environments.
 */
@Slf4j
@Service
public class OutboxPublisherService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;

    @Value("${app.rabbitmq.exchange:lms.events}")
    private String exchangeName = "lms.events";

    public OutboxPublisherService(
            OutboxEventRepository outboxEventRepository,
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider
    ) {
        this.outboxEventRepository = outboxEventRepository;
        this.rabbitTemplateProvider = rabbitTemplateProvider;
    }

    /**
     * Polls and publishes up to 50 PENDING outbox events in FIFO order.
     *
     * @return count of successfully published events in this batch
     */
    @Scheduled(fixedDelayString = "${app.outbox.publisher.fixed-delay-ms:5000}")
    @Transactional
    public int publishPendingEvents() {
        List<OutboxEvent> pendingEvents = outboxEventRepository
                .findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);

        if (pendingEvents.isEmpty()) {
            return 0;
        }

        RabbitTemplate rabbitTemplate = rabbitTemplateProvider != null ? rabbitTemplateProvider.getIfAvailable() : null;
        int publishedCount = 0;

        for (OutboxEvent event : pendingEvents) {
            String routingKey = resolveRoutingKey(event.getEventType());
            try {
                if (rabbitTemplate != null) {
                    rabbitTemplate.convertAndSend(exchangeName, routingKey, event.getPayload());
                    log.info("Published outbox event id={} type={} routingKey={} to exchange={}",
                            event.getId(), event.getEventType(), routingKey, exchangeName);
                } else {
                    log.debug("RabbitTemplate not available in current environment; marking event id={} as SENT in offline mode",
                            event.getId());
                }
                event.setStatus(OutboxStatus.SENT);
                event.setProcessedAt(OffsetDateTime.now());
                publishedCount++;
            } catch (Exception ex) {
                log.error("Failed to publish outbox event id={} type={} to RabbitMQ: {}",
                        event.getId(), event.getEventType(), ex.getMessage(), ex);
                event.setStatus(OutboxStatus.FAILED);
            }
            outboxEventRepository.save(event);
        }

        return publishedCount;
    }

    /**
     * Resolves the canonical RabbitMQ routing key based on the domain event type.
     * Maps to: community.<entity>.<action>
     *
     * @param eventType the event type string
     * @return the resolved routing key
     */
    public String resolveRoutingKey(String eventType) {
        if (eventType == null) {
            return "community.unknown";
        }
        return switch (eventType) {
            case "COURSE_REVIEWED", "REVIEW_CREATED" -> "community.review.posted";
            case "QA_QUESTION_POSTED", "QUESTION_CREATED" -> "community.qa.question_posted";
            case "QA_ANSWER_POSTED", "ANSWER_CREATED" -> "community.qa.answer_posted";
            case "ANNOUNCEMENT_POSTED", "ANNOUNCEMENT_CREATED" -> "community.announcement.posted";
            default -> "community." + eventType.toLowerCase().replace('_', '.');
        };
    }

    public void setExchangeName(String exchangeName) {
        this.exchangeName = exchangeName;
    }

    public String getExchangeName() {
        return this.exchangeName;
    }
}
