package vn.edu.lms.community.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;

import java.math.BigDecimal;
import java.util.UUID;

@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public record CourseInternalResponse(
        @JsonAlias("id") UUID courseId,
        UUID instructorId,
        UUID categoryId,
        String title,
        String slug,
        BigDecimal price,
        Boolean isFree,
        String level,
        String learningMode,
        String status,
        Integer totalChapters,
        Integer totalLessons,
        Integer totalDurationSeconds,
        BigDecimal ratingAvg,
        Integer enrolledCount
) {
    public UUID id() {
        return courseId;
    }
}
