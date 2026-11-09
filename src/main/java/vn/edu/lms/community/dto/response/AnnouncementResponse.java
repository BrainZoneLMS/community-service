package vn.edu.lms.community.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;
import vn.edu.lms.community.domain.entity.Announcement;

public record AnnouncementResponse(
        UUID id,
        UUID courseId,
        UUID instructorId,
        String title,
        String content,
        Boolean isEdited,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static AnnouncementResponse fromEntity(Announcement entity) {
        if (entity == null) {
            return null;
        }
        return new AnnouncementResponse(
                entity.getId(),
                entity.getCourseId(),
                entity.getInstructorId(),
                entity.getTitle(),
                entity.getContent(),
                entity.getIsEdited(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
