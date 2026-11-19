package vn.edu.lms.community.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.edu.lms.community.client.dto.CourseInternalResponse;
import vn.edu.lms.community.client.dto.CourseStatusResponse;
import vn.edu.lms.community.client.dto.EnrollmentCheckResponse;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FeignFallbackTest {

    private final CourseClientFallback courseFallback = new CourseClientFallback();
    private final EnrollmentClientFallback enrollmentFallback = new EnrollmentClientFallback();

    @Test
    @DisplayName("CourseClientFallback returns null for status (Fail-Closed)")
    void courseStatusFallback_ReturnsNull() {
        CourseStatusResponse response = courseFallback.getCourseStatus(UUID.randomUUID());
        assertThat(response).isNull();
    }

    @Test
    @DisplayName("CourseClientFallback returns degraded metadata for getCourseById (Fail-Open)")
    void courseMetadataFallback_ReturnsDegradedDto() {
        UUID id = UUID.randomUUID();
        CourseInternalResponse response = courseFallback.getCourseById(id);
        assertThat(response).isNotNull();
        assertThat(response.courseId()).isEqualTo(id);
        assertThat(response.title()).isEqualTo("Course Information Temporarily Unavailable");
    }

    @Test
    @DisplayName("EnrollmentClientFallback returns null for checkEnrollment (Fail-Closed)")
    void enrollmentCheckFallback_ReturnsNull() {
        EnrollmentCheckResponse response = enrollmentFallback.checkEnrollment(UUID.randomUUID(), UUID.randomUUID());
        assertThat(response).isNull();
    }
}
