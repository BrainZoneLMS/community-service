package vn.edu.lms.community.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(GlobalExceptionHandlerTest.TestExceptionController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @RestController
    static class TestExceptionController {

        @GetMapping("/test/invalid-rating")
        public void triggerInvalidRating() {
            throw new InvalidRatingValueException(6);
        }

        @GetMapping("/test/not-enrolled")
        public void triggerNotEnrolled() {
            throw new NotEnrolledException(UUID.randomUUID(), UUID.randomUUID());
        }

        @GetMapping("/test/course-not-published")
        public void triggerCourseNotPublished() {
            throw new CourseNotPublishedException(UUID.randomUUID(), "DRAFT");
        }

        @GetMapping("/test/already-reviewed")
        public void triggerAlreadyReviewed() {
            throw new AlreadyReviewedException(UUID.randomUUID(), UUID.randomUUID());
        }

        @GetMapping("/test/forbidden-operation")
        public void triggerForbiddenOperation() {
            throw new ForbiddenOperationException("Only thread author or course instructor may resolve this thread.");
        }

        @GetMapping("/test/resource-not-found")
        public void triggerResourceNotFound() {
            throw new ResourceNotFoundException("Review", UUID.randomUUID());
        }

        @GetMapping("/test/course-service-unavailable")
        public void triggerCourseServiceUnavailable() {
            throw new ServiceUnavailableException(CommunityErrorCode.COURSE_SERVICE_UNAVAILABLE, "Course service down");
        }

        @GetMapping("/test/enrollment-service-unavailable")
        public void triggerEnrollmentServiceUnavailable() {
            throw new ServiceUnavailableException(CommunityErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE, "Enrollment service down");
        }

        @GetMapping("/test/auth-protected")
        public String triggerAuthProtected(@RequestHeader("X-User-Id") UUID userId) {
            return "OK: " + userId;
        }
    }

    @Test
    @DisplayName("INVALID_RATING_VALUE returns HTTP 400 and ProblemDetail")
    void handleInvalidRatingValue() throws Exception {
        mockMvc.perform(get("/test/invalid-rating").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value(CommunityErrorCode.INVALID_RATING_VALUE))
                .andExpect(jsonPath("$.title").value("Invalid Rating Value"))
                .andExpect(jsonPath("$.path").value("/test/invalid-rating"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @DisplayName("NOT_ENROLLED returns HTTP 403 and ProblemDetail")
    void handleNotEnrolled() throws Exception {
        mockMvc.perform(get("/test/not-enrolled").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.errorCode").value(CommunityErrorCode.NOT_ENROLLED))
                .andExpect(jsonPath("$.title").value("Not Enrolled"));
    }

    @Test
    @DisplayName("COURSE_NOT_PUBLISHED returns HTTP 403 and ProblemDetail")
    void handleCourseNotPublished() throws Exception {
        mockMvc.perform(get("/test/course-not-published").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.errorCode").value(CommunityErrorCode.COURSE_NOT_PUBLISHED))
                .andExpect(jsonPath("$.title").value("Course Not Published"));
    }

    @Test
    @DisplayName("ALREADY_REVIEWED returns HTTP 409 and ProblemDetail")
    void handleAlreadyReviewed() throws Exception {
        mockMvc.perform(get("/test/already-reviewed").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value(CommunityErrorCode.ALREADY_REVIEWED))
                .andExpect(jsonPath("$.title").value("Already Reviewed"));
    }

    @Test
    @DisplayName("FORBIDDEN_OPERATION returns HTTP 403 and ProblemDetail")
    void handleForbiddenOperation() throws Exception {
        mockMvc.perform(get("/test/forbidden-operation").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.errorCode").value(CommunityErrorCode.FORBIDDEN_OPERATION))
                .andExpect(jsonPath("$.title").value("Forbidden Operation"));
    }

    @Test
    @DisplayName("RESOURCE_NOT_FOUND returns HTTP 404 and ProblemDetail")
    void handleResourceNotFound() throws Exception {
        mockMvc.perform(get("/test/resource-not-found").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value(CommunityErrorCode.RESOURCE_NOT_FOUND))
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }

    @Test
    @DisplayName("COURSE_SERVICE_UNAVAILABLE returns HTTP 503 and ProblemDetail")
    void handleCourseServiceUnavailable() throws Exception {
        mockMvc.perform(get("/test/course-service-unavailable").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.errorCode").value(CommunityErrorCode.COURSE_SERVICE_UNAVAILABLE))
                .andExpect(jsonPath("$.title").value("Service Unavailable"));
    }

    @Test
    @DisplayName("ENROLLMENT_SERVICE_UNAVAILABLE returns HTTP 503 and ProblemDetail")
    void handleEnrollmentServiceUnavailable() throws Exception {
        mockMvc.perform(get("/test/enrollment-service-unavailable").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.errorCode").value(CommunityErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE))
                .andExpect(jsonPath("$.title").value("Service Unavailable"));
    }

    @Test
    @DisplayName("Missing X-User-Id returns HTTP 401 UNAUTHORIZED")
    void handleMissingUserIdHeader() throws Exception {
        mockMvc.perform(get("/test/auth-protected").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.errorCode").value(CommunityErrorCode.UNAUTHORIZED))
                .andExpect(jsonPath("$.title").value("Unauthorized"));
    }
}
