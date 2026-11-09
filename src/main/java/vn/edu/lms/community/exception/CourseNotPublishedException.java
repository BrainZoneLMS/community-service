package vn.edu.lms.community.exception;

import java.util.UUID;

public class CourseNotPublishedException extends RuntimeException {

    private final UUID courseId;
    private final String status;

    public CourseNotPublishedException(String message) {
        super(message);
        this.courseId = null;
        this.status = null;
    }

    public CourseNotPublishedException(UUID courseId, String status) {
        super(String.format("Course [%s] is currently '%s'. Interactions are only permitted for PUBLISHED courses.", courseId, status));
        this.courseId = courseId;
        this.status = status;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public String getStatus() {
        return status;
    }
}
