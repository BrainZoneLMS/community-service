package vn.edu.lms.community.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import vn.edu.lms.community.client.dto.EnrollmentCheckResponse;

import java.util.UUID;

@FeignClient(
        name = "enrollment-service",
        url = "${app.services.enrollment-url:http://localhost:8084}",
        fallback = EnrollmentClientFallback.class
)
public interface EnrollmentClient {

    @GetMapping("/internal/enrollments/check")
    EnrollmentCheckResponse checkEnrollment(
            @RequestParam("studentId") UUID studentId,
            @RequestParam("courseId") UUID courseId
    );
}
