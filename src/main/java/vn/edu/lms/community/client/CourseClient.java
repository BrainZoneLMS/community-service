package vn.edu.lms.community.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import vn.edu.lms.community.client.dto.CourseInternalResponse;
import vn.edu.lms.community.client.dto.CourseStatusResponse;

import java.util.Map;
import java.util.UUID;

@FeignClient(
        name = "course-service",
        url = "${app.services.course-url:http://localhost:8082}",
        fallback = CourseClientFallback.class
)
public interface CourseClient {

    @GetMapping("/api/v1/courses/ping")
    Map<String, Object> ping();

    @GetMapping("/internal/courses/{id}/status")
    CourseStatusResponse getCourseStatus(@PathVariable("id") UUID id);

    @GetMapping("/internal/courses/{id}")
    CourseInternalResponse getCourseById(@PathVariable("id") UUID id);
}
