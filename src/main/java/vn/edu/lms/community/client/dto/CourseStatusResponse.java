package vn.edu.lms.community.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;

import java.util.UUID;

@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public record CourseStatusResponse(
        UUID courseId,
        String status,
        UUID instructorId,
        String title,
        Boolean isEnrollable,
        Boolean isPublished
) {
    public Boolean isPublished() {
        return Boolean.TRUE.equals(isPublished) || "PUBLISHED".equalsIgnoreCase(status);
    }
}
