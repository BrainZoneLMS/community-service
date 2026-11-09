package vn.edu.lms.community.dto.response;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Summary aggregation response for course reviews and rating breakdown.
 */
public record CourseReviewSummaryResponse(
        UUID courseId,
        Double averageRating,
        Long totalReviews,
        Map<String, Long> breakdown,
        Map<String, Double> breakdownPercent
) {
    public boolean isSuccess() {
        return true;
    }

    public Map<String, Object> getData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("courseId", courseId);
        data.put("averageRating", averageRating);
        data.put("totalReviews", totalReviews);
        data.put("breakdown", breakdown);
        data.put("breakdownPercent", breakdownPercent);
        return data;
    }
}
