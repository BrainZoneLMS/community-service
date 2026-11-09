package vn.edu.lms.community.exception;

import java.util.UUID;

public class NotEnrolledException extends RuntimeException {

    private final UUID studentId;
    private final UUID courseId;

    public NotEnrolledException(String message) {
        super(message);
        this.studentId = null;
        this.courseId = null;
    }

    public NotEnrolledException(UUID studentId, UUID courseId) {
        super(String.format("Student [%s] is not actively enrolled in course [%s].", studentId, courseId));
        this.studentId = studentId;
        this.courseId = courseId;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public UUID getCourseId() {
        return courseId;
    }
}
