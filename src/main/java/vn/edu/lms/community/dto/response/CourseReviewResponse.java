package vn.edu.lms.community.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;
import vn.edu.lms.community.domain.entity.CourseReview;

/**
 * Response payload representing a course review.
 */
public record CourseReviewResponse(
        UUID id,
        UUID courseId,
        UUID studentId,
        Short rating,
        String comment,
        Boolean isEdited,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static CourseReviewResponse fromEntity(CourseReview entity) {
        if (entity == null) {
            return null;
        }
        return new CourseReviewResponse(
                entity.getId(),
                entity.getCourseId(),
                entity.getStudentId(),
                entity.getRating(),
                entity.getComment(),
                entity.getIsEdited(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
