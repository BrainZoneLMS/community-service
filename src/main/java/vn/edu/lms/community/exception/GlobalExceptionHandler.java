package vn.edu.lms.community.exception;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Global RFC 7807 Exception Handler for community-service.
 * Guarantees standard ProblemDetail responses with timestamp, path, errorCode, and field errors.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String BASE_ERROR_URI = "https://api.lms.com/errors/community/";

    /**
     * 1. INVALID_RATING_VALUE (400 Bad Request)
     */
    @ExceptionHandler(InvalidRatingValueException.class)
    public ProblemDetail handleInvalidRatingValue(InvalidRatingValueException ex, HttpServletRequest request) {
        log.warn("Invalid rating value: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "invalid-rating-value"));
        problem.setTitle("Invalid Rating Value");
        problem.setProperty("errorCode", CommunityErrorCode.INVALID_RATING_VALUE);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * 2. NOT_ENROLLED (403 Forbidden)
     */
    @ExceptionHandler(NotEnrolledException.class)
    public ProblemDetail handleNotEnrolled(NotEnrolledException ex, HttpServletRequest request) {
        log.warn("Not enrolled violation: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "not-enrolled"));
        problem.setTitle("Not Enrolled");
        problem.setProperty("errorCode", CommunityErrorCode.NOT_ENROLLED);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * 3. COURSE_NOT_PUBLISHED (403 Forbidden)
     */
    @ExceptionHandler(CourseNotPublishedException.class)
    public ProblemDetail handleCourseNotPublished(CourseNotPublishedException ex, HttpServletRequest request) {
        log.warn("Course not published violation: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "course-not-published"));
        problem.setTitle("Course Not Published");
        problem.setProperty("errorCode", CommunityErrorCode.COURSE_NOT_PUBLISHED);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * 4. ALREADY_REVIEWED (409 Conflict)
     */
    @ExceptionHandler(AlreadyReviewedException.class)
    public ProblemDetail handleAlreadyReviewed(AlreadyReviewedException ex, HttpServletRequest request) {
        log.warn("Duplicate review attempt: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "already-reviewed"));
        problem.setTitle("Already Reviewed");
        problem.setProperty("errorCode", CommunityErrorCode.ALREADY_REVIEWED);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * 5. FORBIDDEN_OPERATION (403 Forbidden)
     */
    @ExceptionHandler(ForbiddenOperationException.class)
    public ProblemDetail handleForbiddenOperation(ForbiddenOperationException ex, HttpServletRequest request) {
        log.warn("Forbidden operation: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "forbidden-operation"));
        problem.setTitle("Forbidden Operation");
        problem.setProperty("errorCode", CommunityErrorCode.FORBIDDEN_OPERATION);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * 6. RESOURCE_NOT_FOUND (404 Not Found)
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        log.warn("Resource not found: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "not-found"));
        problem.setTitle("Resource Not Found");
        problem.setProperty("errorCode", CommunityErrorCode.RESOURCE_NOT_FOUND);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * 7 & 8. SERVICE_UNAVAILABLE (503 Service Unavailable)
     * Handles both COURSE_SERVICE_UNAVAILABLE and ENROLLMENT_SERVICE_UNAVAILABLE
     */
    @ExceptionHandler(ServiceUnavailableException.class)
    public ProblemDetail handleServiceUnavailable(ServiceUnavailableException ex, HttpServletRequest request) {
        log.error("Downstream service unavailable: [{}] {} | Path: {}", ex.getErrorCode(), ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        String errorSlug = CommunityErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE.equals(ex.getErrorCode())
                ? "enrollment-service-unavailable"
                : "course-service-unavailable";
        problem.setType(URI.create(BASE_ERROR_URI + errorSlug));
        problem.setTitle("Service Unavailable");
        problem.setProperty("errorCode", ex.getErrorCode());
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Fallback for Resilience4j CallNotPermittedException (Circuit Breaker OPEN)
     */
    @ExceptionHandler(CallNotPermittedException.class)
    public ProblemDetail handleCallNotPermitted(CallNotPermittedException ex, HttpServletRequest request) {
        log.error("Resilience4j Circuit Breaker Open: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        String circuitName = ex.getCausingCircuitBreakerName() != null ? ex.getCausingCircuitBreakerName().toLowerCase() : "";
        String errorCode = circuitName.contains("enrollment")
                ? CommunityErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE
                : CommunityErrorCode.COURSE_SERVICE_UNAVAILABLE;

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Upstream service circuit breaker is open. Please retry later."
        );
        problem.setType(URI.create(BASE_ERROR_URI + (errorCode.equals(CommunityErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE) ? "enrollment-service-unavailable" : "course-service-unavailable")));
        problem.setTitle("Service Unavailable");
        problem.setProperty("errorCode", errorCode);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * 9. VALIDATION_FAILED (400 Bad Request) - MethodArgumentNotValidException
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest request) {
        log.warn("Validation failed on path: {}", request.getRequestURI());
        Map<String, String> errors = new HashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }

        String errorCode = errors.containsKey("rating") && errors.size() == 1
                ? CommunityErrorCode.INVALID_RATING_VALUE
                : CommunityErrorCode.VALIDATION_FAILED;

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Validation failed for request parameters"
        );
        problem.setType(URI.create(BASE_ERROR_URI + (errorCode.equals(CommunityErrorCode.INVALID_RATING_VALUE) ? "invalid-rating-value" : "validation-failed")));
        problem.setTitle(errorCode.equals(CommunityErrorCode.INVALID_RATING_VALUE) ? "Invalid Rating Value" : "Validation Failed");
        problem.setProperty("errorCode", errorCode);
        problem.setProperty("errors", errors);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * 9b. VALIDATION_FAILED - HandlerMethodValidationException & ConstraintViolationException
     */
    @ExceptionHandler({
            HandlerMethodValidationException.class,
            ConstraintViolationException.class,
            IllegalArgumentException.class
    })
    public ProblemDetail handleGenericValidationErrors(Exception ex, HttpServletRequest request) {
        log.warn("Parameter validation error on path {}: {}", request.getRequestURI(), ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "validation-failed"));
        problem.setTitle("Validation Failed");
        problem.setProperty("errorCode", CommunityErrorCode.VALIDATION_FAILED);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * 9c. VALIDATION_FAILED - HttpMessageNotReadableException & MethodArgumentTypeMismatchException
     */
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ProblemDetail handleMalformedRequest(Exception ex, HttpServletRequest request) {
        log.warn("Malformed HTTP request on path {}: {}", request.getRequestURI(), ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Malformed request body or parameter type mismatch."
        );
        problem.setType(URI.create(BASE_ERROR_URI + "validation-failed"));
        problem.setTitle("Validation Failed");
        problem.setProperty("errorCode", CommunityErrorCode.VALIDATION_FAILED);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * 10. UNAUTHORIZED (401 Unauthorized) - MissingRequestHeaderException (X-User-Id) & UnauthorizedException
     */
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail handleMissingHeader(MissingRequestHeaderException ex, HttpServletRequest request) {
        if ("X-User-Id".equalsIgnoreCase(ex.getHeaderName())) {
            log.warn("Missing required identity header X-User-Id on path: {}", request.getRequestURI());
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required: missing X-User-Id header."
            );
            problem.setType(URI.create(BASE_ERROR_URI + "unauthorized"));
            problem.setTitle("Unauthorized");
            problem.setProperty("errorCode", CommunityErrorCode.UNAUTHORIZED);
            attachCommonProperties(problem, request);
            return problem;
        }

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Missing required header: " + ex.getHeaderName()
        );
        problem.setType(URI.create(BASE_ERROR_URI + "validation-failed"));
        problem.setTitle("Validation Failed");
        problem.setProperty("errorCode", CommunityErrorCode.VALIDATION_FAILED);
        attachCommonProperties(problem, request);
        return problem;
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ProblemDetail handleUnauthorized(UnauthorizedException ex, HttpServletRequest request) {
        log.warn("Unauthorized request on path {}: {}", request.getRequestURI(), ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "unauthorized"));
        problem.setTitle("Unauthorized");
        problem.setProperty("errorCode", CommunityErrorCode.UNAUTHORIZED);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * NoResourceFoundException (404 Not Found)
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail handleNoResourceFound(NoResourceFoundException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "Endpoint not found: " + request.getRequestURI()
        );
        problem.setType(URI.create(BASE_ERROR_URI + "not-found"));
        problem.setTitle("Resource Not Found");
        problem.setProperty("errorCode", CommunityErrorCode.RESOURCE_NOT_FOUND);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * HttpRequestMethodNotSupportedException (405 Method Not Allowed)
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ProblemDetail handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.METHOD_NOT_ALLOWED, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "method-not-allowed"));
        problem.setTitle("Method Not Allowed");
        problem.setProperty("errorCode", "METHOD_NOT_ALLOWED");
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * General unexpected exceptions (500 Internal Server Error)
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneralException(Exception ex, HttpServletRequest request) {
        log.error("Unhandled unexpected exception on path {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected internal error occurred. Please contact system administrator."
        );
        problem.setType(URI.create(BASE_ERROR_URI + "internal-server-error"));
        problem.setTitle("Internal Server Error");
        problem.setProperty("errorCode", CommunityErrorCode.INTERNAL_SERVER_ERROR);
        attachCommonProperties(problem, request);
        return problem;
    }

    private void attachCommonProperties(ProblemDetail problem, HttpServletRequest request) {
        problem.setProperty("timestamp", Instant.now());
        problem.setProperty("path", request.getRequestURI());
        problem.setInstance(URI.create(request.getRequestURI()));
    }
}