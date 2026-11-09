package vn.edu.lms.community.controller;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.lms.community.dto.request.CreateAnnouncementRequest;
import vn.edu.lms.community.dto.request.UpdateAnnouncementRequest;
import vn.edu.lms.community.dto.response.AnnouncementResponse;
import vn.edu.lms.community.dto.response.ApiResponse;
import vn.edu.lms.community.service.AnnouncementService;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AnnouncementController {

    AnnouncementService announcementService;

    /**
     * 17. POST /api/v1/instructor/courses/{courseId}/announcements
     * Course instructor or admin posts an announcement.
     */
    @PostMapping("/instructor/courses/{courseId}/announcements")
    public ResponseEntity<ApiResponse<AnnouncementResponse>> createAnnouncement(
            @PathVariable UUID courseId,
            @RequestHeader("X-User-Id") UUID instructorId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody CreateAnnouncementRequest request) {

        AnnouncementResponse response = announcementService.createAnnouncement(courseId, instructorId, roles, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    /**
     * 18. GET /api/v1/courses/{courseId}/announcements
     * Public endpoint to get paginated announcements for a course, newest first.
     */
    @GetMapping("/courses/{courseId}/announcements")
    public ResponseEntity<ApiResponse<Page<AnnouncementResponse>>> getAnnouncements(
            @PathVariable UUID courseId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Page<AnnouncementResponse> announcements = announcementService.getAnnouncements(courseId, page, size);
        return ResponseEntity.ok(ApiResponse.success(announcements));
    }

    /**
     * 19. GET /api/v1/courses/{courseId}/announcements/{id}
     * Public endpoint to get single announcement detail by ID.
     */
    @GetMapping("/courses/{courseId}/announcements/{id}")
    public ResponseEntity<ApiResponse<AnnouncementResponse>> getAnnouncementById(
            @PathVariable UUID courseId,
            @PathVariable UUID id) {

        AnnouncementResponse announcement = announcementService.getAnnouncementById(courseId, id);
        return ResponseEntity.ok(ApiResponse.success(announcement));
    }

    /**
     * 20. PUT /api/v1/instructor/courses/{courseId}/announcements/{id}
     * Update title/content; instructor of course or Admin only.
     */
    @PutMapping("/instructor/courses/{courseId}/announcements/{id}")
    public ResponseEntity<ApiResponse<AnnouncementResponse>> updateAnnouncement(
            @PathVariable UUID courseId,
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody UpdateAnnouncementRequest request) {

        AnnouncementResponse response = announcementService.updateAnnouncement(courseId, id, userId, roles, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * 21. DELETE /api/v1/instructor/courses/{courseId}/announcements/{id}
     * Soft-delete announcement; instructor of course or Admin only.
     */
    @DeleteMapping("/instructor/courses/{courseId}/announcements/{id}")
    public ResponseEntity<ApiResponse<Map<String, String>>> deleteAnnouncement(
            @PathVariable UUID courseId,
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles) {

        announcementService.deleteAnnouncement(courseId, id, userId, roles);
        return ResponseEntity.ok(ApiResponse.success(Map.of("message", "Announcement deleted successfully")));
    }
}
