package vn.edu.lms.community.dto.response;

import vn.edu.lms.community.domain.enums.AuthorRole;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record AnswerResponse(
        UUID id,
        UUID threadId,
        UUID parentId,
        UUID authorId,
        AuthorRole authorRole,
        Boolean isInstructorAnswer,
        String content,
        Boolean isEdited,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<AnswerResponse> replies
) {}
