package vn.edu.lms.community.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for submitting or updating a course review.
 * Invariant: rating must be an integer between 1 and 5 inclusive.
 */
public record CreateReviewRequest(
        @NotNull(message = "Rating is required")
        @Min(value = 1, message = "Rating must be between 1 and 5")
        @Max(value = 5, message = "Rating must be between 1 and 5")
        Short rating,

        @Size(max = 2000, message = "Comment must not exceed 2000 characters")
        String comment
) {}
