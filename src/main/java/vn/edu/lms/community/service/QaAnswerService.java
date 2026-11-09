package vn.edu.lms.community.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.community.domain.entity.LessonQuestion;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.domain.entity.QaAnswer;
import vn.edu.lms.community.domain.enums.AuthorRole;
import vn.edu.lms.community.domain.enums.OutboxStatus;
import vn.edu.lms.community.dto.request.CreateAnswerRequest;
import vn.edu.lms.community.dto.request.UpdateAnswerRequest;
import vn.edu.lms.community.dto.response.AnswerResponse;
import vn.edu.lms.community.exception.ResourceNotFoundException;
import vn.edu.lms.community.mapper.QaAnswerMapper;
import vn.edu.lms.community.repository.LessonQuestionRepository;
import vn.edu.lms.community.repository.OutboxEventRepository;
import vn.edu.lms.community.repository.QaAnswerRepository;
import vn.edu.lms.community.util.SecurityUtils;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class QaAnswerService {

    QaAnswerRepository qaAnswerRepository;
    LessonQuestionRepository questionRepository;
    OutboxEventRepository outboxEventRepository;
    QaAnswerMapper qaAnswerMapper;
    ObjectMapper objectMapper;

    @Transactional
    public AnswerResponse createAnswer(UUID threadId, UUID authorId, String roles, CreateAnswerRequest request) {
        LessonQuestion thread = questionRepository.findById(threadId)
                .orElseThrow(() -> new ResourceNotFoundException("Thread not found with ID: " + threadId));

        if (Boolean.TRUE.equals(thread.getIsDeleted())) {
            throw new ResourceNotFoundException("Thread not found with ID: " + threadId);
        }

        AuthorRole authorRole = SecurityUtils.determineAuthorRole(roles);
        boolean isInstructor = (authorRole == AuthorRole.ROLE_INSTRUCTOR);

        if (request.parentId() != null) {
            QaAnswer parent = qaAnswerRepository.findById(request.parentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Parent answer not found with ID: " + request.parentId()));

            if (!parent.getThreadId().equals(threadId)) {
                throw new IllegalArgumentException("Parent answer does not belong to the same thread");
            }

            if (parent.getParentId() != null) {
                throw new IllegalArgumentException("Maximum nesting depth of 2 levels exceeded");
            }
        }

        QaAnswer answer = QaAnswer.builder()
                .threadId(threadId)
                .parentId(request.parentId())
                .authorId(authorId)
                .authorRole(authorRole)
                .isInstructorAnswer(isInstructor)
                .content(request.content().trim())
                .isEdited(false)
                .isDeleted(false)
                .build();

        QaAnswer saved = qaAnswerRepository.save(answer);

        recordOutboxEvent("QA_ANSWER", saved.getId(), "QA_ANSWER_POSTED", Map.of(
                "answerId", saved.getId(),
                "threadId", saved.getThreadId(),
                "parentId", saved.getParentId() != null ? saved.getParentId().toString() : "",
                "authorId", saved.getAuthorId(),
                "authorRole", saved.getAuthorRole().name(),
                "action", "CREATED"
        ));

        return qaAnswerMapper.toAnswerResponse(saved, List.of());
    }

    @Transactional
    public AnswerResponse updateAnswer(UUID answerId, UUID userId, String roles, UpdateAnswerRequest request) {
        QaAnswer answer = qaAnswerRepository.findById(answerId)
                .orElseThrow(() -> new ResourceNotFoundException("Answer not found with ID: " + answerId));

        if (Boolean.TRUE.equals(answer.getIsDeleted())) {
            throw new ResourceNotFoundException("Answer not found with ID: " + answerId);
        }

        SecurityUtils.checkOwnershipOrAdmin(userId, answer.getAuthorId(), roles);

        answer.setContent(request.content().trim());
        answer.setIsEdited(true);

        QaAnswer saved = qaAnswerRepository.save(answer);
        return qaAnswerMapper.toAnswerResponse(saved, List.of());
    }

    @Transactional
    public void deleteAnswer(UUID answerId, UUID userId, String roles) {
        QaAnswer answer = qaAnswerRepository.findById(answerId)
                .orElseThrow(() -> new ResourceNotFoundException("Answer not found with ID: " + answerId));

        if (Boolean.TRUE.equals(answer.getIsDeleted())) {
            throw new ResourceNotFoundException("Answer not found with ID: " + answerId);
        }

        SecurityUtils.checkOwnershipOrAdmin(userId, answer.getAuthorId(), roles);

        boolean hasReplies = qaAnswerRepository.existsByParentIdAndIsDeletedFalse(answerId);

        answer.setIsDeleted(true);
        answer.setDeletedAt(OffsetDateTime.now());
        if (hasReplies) {
            answer.setContent("[Bình luận này đã bị xóa bởi tác giả]");
        }
        qaAnswerRepository.save(answer);
    }

    private void recordOutboxEvent(String aggregateType, UUID aggregateId, String eventType, Map<String, Object> payloadMap) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", UUID.randomUUID().toString());
        envelope.put("eventType", eventType);
        envelope.put("occurredAt", Instant.now().toString());
        envelope.put("producer", "community-service");
        envelope.put("version", "1.0");
        envelope.put("correlationId", UUID.randomUUID().toString());
        envelope.put("payload", payloadMap);

        try {
            String payloadJson = objectMapper.writeValueAsString(envelope);
            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .aggregateType(aggregateType)
                    .aggregateId(aggregateId)
                    .eventType(eventType)
                    .payload(payloadJson)
                    .status(OutboxStatus.PENDING)
                    .build();
            outboxEventRepository.save(outboxEvent);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox event {}: {}", eventType, e.getMessage(), e);
            throw new IllegalStateException("Failed to serialize outbox event payload", e);
        }
    }
}
