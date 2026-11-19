package vn.edu.lms.community.exception;

/**
 * Standardized RFC 7807 error codes for community-service.
 */
public final class CommunityErrorCode {

    private CommunityErrorCode() {}

    public static final String INVALID_RATING_VALUE = "INVALID_RATING_VALUE";
    public static final String NOT_ENROLLED = "NOT_ENROLLED";
    public static final String COURSE_NOT_PUBLISHED = "COURSE_NOT_PUBLISHED";
    public static final String ALREADY_REVIEWED = "ALREADY_REVIEWED";
    public static final String FORBIDDEN_OPERATION = "FORBIDDEN_OPERATION";
    public static final String RESOURCE_NOT_FOUND = "RESOURCE_NOT_FOUND";
    public static final String COURSE_SERVICE_UNAVAILABLE = "COURSE_SERVICE_UNAVAILABLE";
    public static final String ENROLLMENT_SERVICE_UNAVAILABLE = "ENROLLMENT_SERVICE_UNAVAILABLE";
    public static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    public static final String UNAUTHORIZED = "UNAUTHORIZED";
    public static final String INTERNAL_SERVER_ERROR = "INTERNAL_SERVER_ERROR";
}
