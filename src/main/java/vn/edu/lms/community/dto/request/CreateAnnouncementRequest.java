package vn.edu.lms.community.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAnnouncementRequest(
        @NotBlank(message = "Announcement title must not be blank")
        @Size(max = 255, message = "Announcement title must not exceed 255 characters")
        String title,

        @NotBlank(message = "Announcement content must not be blank")
        String content
) {
}
