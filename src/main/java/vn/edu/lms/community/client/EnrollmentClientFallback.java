package vn.edu.lms.community.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vn.edu.lms.community.client.dto.EnrollmentCheckResponse;

import java.util.UUID;

@Slf4j
@Component
public class EnrollmentClientFallback implements EnrollmentClient {

    @Override
    public EnrollmentCheckResponse checkEnrollment(UUID studentId, UUID courseId) {
        log.warn("EnrollmentClient fallback triggered for checkEnrollment: studentId={}, courseId={}", studentId, courseId);
        // Fail-Closed: returns null to signal upstream unavailability on enrollment checks
        return null;
    }
}
