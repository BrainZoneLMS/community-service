package vn.edu.lms.community.dto.response;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record QuestionDetailResponse(
        UUID id,
        UUID courseId,
        UUID lessonId,
        UUID studentId,
        String title,
        String content,
        Integer videoTimestampSeconds,
        Boolean isPinned,
        Boolean isResolved,
        Boolean isEdited,
        Integer answersCount,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<AnswerResponse> answers
) {}
