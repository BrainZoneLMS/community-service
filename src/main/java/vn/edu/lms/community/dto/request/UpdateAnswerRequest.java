package vn.edu.lms.community.dto.request;

import jakarta.validation.constraints.NotBlank;

public record UpdateAnswerRequest(
        @NotBlank(message = "Content is required")
        String content
) {}
