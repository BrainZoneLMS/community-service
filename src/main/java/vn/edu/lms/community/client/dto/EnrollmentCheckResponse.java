package vn.edu.lms.community.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;

import java.util.UUID;

@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public record EnrollmentCheckResponse(
        UUID studentId,
        UUID courseId,
        @JsonAlias("isEnrolled") boolean enrolled,
        @JsonAlias("enrollmentStatus") String status
) {
    public boolean isActive() {
        return enrolled && "ACTIVE".equalsIgnoreCase(status);
    }
}
