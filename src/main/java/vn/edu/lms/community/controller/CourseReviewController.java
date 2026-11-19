package vn.edu.lms.community.controller;

import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import vn.edu.lms.community.dto.request.CreateReviewRequest;
import vn.edu.lms.community.dto.request.UpdateReviewRequest;
import vn.edu.lms.community.dto.response.ApiResponse;
import vn.edu.lms.community.dto.response.CourseReviewResponse;
import vn.edu.lms.community.dto.response.CourseReviewSummaryResponse;
import vn.edu.lms.community.dto.response.CreateReviewResponse;
import vn.edu.lms.community.service.CourseReviewService;
import vn.edu.lms.community.util.SecurityUtils;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseReviewController {

    CourseReviewService reviewService;

    /**
     * 1. POST /api/v1/courses/{courseId}/reviews
     * Post a course review. Role: ROLE_STUDENT or ROLE_ADMIN.
     */
    @PostMapping("/courses/{courseId}/reviews")
    public ResponseEntity<CreateReviewResponse> createReview(
            @PathVariable UUID courseId,
            @RequestHeader("X-User-Id") UUID studentId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody CreateReviewRequest request) {

        if (roles != null && !roles.isBlank()) {
            SecurityUtils.checkStudentOrAdmin(roles);
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.createReview(courseId, studentId, request));
    }

    /**
     * 2. GET /api/v1/courses/{courseId}/reviews
     * Public endpoint to get paginated active reviews with optional rating filter.
     */
    @GetMapping("/courses/{courseId}/reviews")
    public ResponseEntity<ApiResponse<Page<CourseReviewResponse>>> getReviews(
            @PathVariable UUID courseId,
            @RequestParam(required = false) Short rating,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        Page<CourseReviewResponse> page = reviewService.getReviews(courseId, rating, pageable);
        return ResponseEntity.ok(ApiResponse.ok(page));
    }

    /**
     * 3. GET /api/v1/courses/{courseId}/reviews/summary
     * Public endpoint to get review aggregation summary and rating breakdown.
     */
    @GetMapping("/courses/{courseId}/reviews/summary")
    public ResponseEntity<ApiResponse<CourseReviewSummaryResponse>> getReviewSummary(
            @PathVariable UUID courseId) {

        CourseReviewSummaryResponse summary = reviewService.getReviewSummary(courseId);
        return ResponseEntity.ok(ApiResponse.ok(summary));
    }

    /**
     * 4. GET /api/v1/courses/{courseId}/reviews/me
     * Get the authenticated student's active review for the course.
     */
    @GetMapping("/courses/{courseId}/reviews/me")
    public ResponseEntity<ApiResponse<CourseReviewResponse>> getMyReview(
            @PathVariable UUID courseId,
            @RequestHeader("X-User-Id") UUID studentId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles) {

        if (roles != null && !roles.isBlank()) {
            SecurityUtils.checkStudentOrAdmin(roles);
        }

        CourseReviewResponse review = reviewService.getMyReview(courseId, studentId);
        return ResponseEntity.ok(ApiResponse.ok(review));
    }

    /**
     * 5. PUT /api/v1/courses/{courseId}/reviews/me
     * Update the authenticated student's review.
     */
    @PutMapping("/courses/{courseId}/reviews/me")
    public ResponseEntity<ApiResponse<CourseReviewResponse>> updateMyReview(
            @PathVariable UUID courseId,
            @RequestHeader("X-User-Id") UUID studentId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody UpdateReviewRequest request) {

        if (roles != null && !roles.isBlank()) {
            SecurityUtils.checkStudentOrAdmin(roles);
        }

        CourseReviewResponse updated = reviewService.updateMyReview(courseId, studentId, request);
        return ResponseEntity.ok(ApiResponse.ok(updated));
    }

    /**
     * 6. DELETE /api/v1/courses/{courseId}/reviews/me
     * Soft delete the authenticated student's review.
     */
    @DeleteMapping("/courses/{courseId}/reviews/me")
    public ResponseEntity<ApiResponse<Map<String, Object>>> deleteMyReview(
            @PathVariable UUID courseId,
            @RequestHeader("X-User-Id") UUID studentId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles) {

        if (roles != null && !roles.isBlank()) {
            SecurityUtils.checkStudentOrAdmin(roles);
        }

        reviewService.deleteMyReview(courseId, studentId);
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "success", true,
                "message", "Review deleted successfully"
        )));
    }
}