package vn.edu.lms.community.dto.request;

import jakarta.validation.constraints.NotNull;

public record PinQuestionRequest(
        @NotNull(message = "isPinned is required")
        Boolean isPinned
) {}
