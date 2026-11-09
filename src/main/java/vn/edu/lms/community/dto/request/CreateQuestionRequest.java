package vn.edu.lms.community.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateQuestionRequest(
        @NotNull(message = "Course ID is required")
        UUID courseId,

        @NotBlank(message = "Title is required")
        @Size(max = 255, message = "Title cannot exceed 255 characters")
        String title,

        @NotBlank(message = "Content is required")
        String content,

        @PositiveOrZero(message = "Video timestamp must be non-negative")
        Integer videoTimestampSeconds
) {}
