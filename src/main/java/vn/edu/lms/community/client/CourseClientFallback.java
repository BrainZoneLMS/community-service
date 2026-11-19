package vn.edu.lms.community.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vn.edu.lms.community.client.dto.CourseInternalResponse;
import vn.edu.lms.community.client.dto.CourseStatusResponse;

import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class CourseClientFallback implements CourseClient {

    @Override
    public Map<String, Object> ping() {
        log.warn("CourseClient fallback triggered for ping");
        return Map.of("status", "UNAVAILABLE", "message", "Course service fallback triggered");
    }

    @Override
    public CourseStatusResponse getCourseStatus(UUID id) {
        log.warn("CourseClient fallback triggered for getCourseStatus: courseId={}", id);
        // Fail-Closed: returns null to signal upstream unavailability on mutating checks
        return null;
    }

    @Override
    public CourseInternalResponse getCourseById(UUID id) {
        log.warn("CourseClient fallback triggered for getCourseById: courseId={}", id);
        // Fail-Open: returns degraded metadata so public read flows are not blocked
        return CourseInternalResponse.builder()
                .courseId(id)
                .title("Course Information Temporarily Unavailable")
                .status("UNKNOWN")
                .build();
    }
}
