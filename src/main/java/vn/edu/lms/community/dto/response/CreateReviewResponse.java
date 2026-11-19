package vn.edu.lms.community.dto.response;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import vn.edu.lms.community.domain.entity.CourseReview;

/**
 * Response payload representing a created or updated course review.
 */
public record CreateReviewResponse(
        UUID id,
        UUID courseId,
        UUID studentId,
        Short rating,
        String comment,
        Boolean isEdited,
        OffsetDateTime createdAt
) {
    public boolean isSuccess() {
        return true;
    }

    public Map<String, Object> getData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("courseId", courseId);
        data.put("studentId", studentId);
        data.put("rating", rating);
        data.put("comment", comment);
        data.put("isEdited", isEdited);
        data.put("createdAt", createdAt);
        return data;
    }

    public static CreateReviewResponse fromEntity(CourseReview entity) {
        if (entity == null) {
            return null;
        }
        return new CreateReviewResponse(
                entity.getId(),
                entity.getCourseId(),
                entity.getStudentId(),
                entity.getRating(),
                entity.getComment(),
                entity.getIsEdited(),
                entity.getCreatedAt()
        );
    }
}
