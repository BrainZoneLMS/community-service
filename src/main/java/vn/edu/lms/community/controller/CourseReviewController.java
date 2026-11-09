package vn.edu.lms.community.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import vn.edu.lms.community.dto.request.CreateReviewRequest;
import vn.edu.lms.community.dto.response.CreateReviewResponse;
import vn.edu.lms.community.service.CourseReviewService;
import vn.edu.lms.community.util.SecurityUtils;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseReviewController {

    CourseReviewService reviewService;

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
}