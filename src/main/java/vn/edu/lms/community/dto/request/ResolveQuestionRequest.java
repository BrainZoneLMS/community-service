package vn.edu.lms.community.dto.request;

import jakarta.validation.constraints.NotNull;

public record ResolveQuestionRequest(
        @NotNull(message = "isResolved is required")
        Boolean isResolved
) {}
