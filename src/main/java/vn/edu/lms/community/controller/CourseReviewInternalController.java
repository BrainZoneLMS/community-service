package vn.edu.lms.community.controller;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import vn.edu.lms.community.dto.response.CourseRatingBreakdownResponse;
import vn.edu.lms.community.service.CourseReviewService;

/**
 * 22. GET /internal/reviews/courses/{courseId}/breakdown
 * Internal microservice controller providing review breakdown & rating aggregates for BFF / course-service.
 */
@RestController
@RequestMapping("/internal/reviews")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseReviewInternalController {

    CourseReviewService reviewService;

    @GetMapping("/courses/{courseId}/breakdown")
    public ResponseEntity<CourseRatingBreakdownResponse> getCourseRatingBreakdown(
            @PathVariable UUID courseId) {

        CourseRatingBreakdownResponse breakdown = reviewService.getInternalBreakdown(courseId);
        return ResponseEntity.ok(breakdown);
    }
}
