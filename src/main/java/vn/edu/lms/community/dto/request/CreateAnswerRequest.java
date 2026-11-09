package vn.edu.lms.community.dto.request;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record CreateAnswerRequest(
        UUID parentId,

        @NotBlank(message = "Content is required")
        String content
) {}
