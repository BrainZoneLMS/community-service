package vn.edu.lms.community.dto.response;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Internal rating breakdown response for BFF / course-service analytics.
 */
public record CourseRatingBreakdownResponse(
        UUID courseId,
        Double ratingAvg,
        Long totalReviews,
        Map<String, Long> starBreakdown,
        List<RecentReviewSummary> recentReviews
) {
    public record RecentReviewSummary(
            UUID reviewId,
            String studentName,
            Short rating,
            String commentSnippet,
            OffsetDateTime createdAt
    ) {}
}
