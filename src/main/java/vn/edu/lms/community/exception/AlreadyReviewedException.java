package vn.edu.lms.community.exception;

import java.util.UUID;

public class AlreadyReviewedException extends RuntimeException {

    private final UUID studentId;
    private final UUID courseId;

    public AlreadyReviewedException(String message) {
        super(message);
        this.studentId = null;
        this.courseId = null;
    }

    public AlreadyReviewedException(UUID studentId, UUID courseId) {
        super(String.format("Student [%s] has already submitted an active review for course [%s]. Use the update endpoint to modify your review.", studentId, courseId));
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
