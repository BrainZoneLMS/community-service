package vn.edu.lms.community.controller;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.lms.community.dto.request.CreateQuestionRequest;
import vn.edu.lms.community.dto.request.PinQuestionRequest;
import vn.edu.lms.community.dto.request.ResolveQuestionRequest;
import vn.edu.lms.community.dto.request.UpdateQuestionRequest;
import vn.edu.lms.community.dto.response.ApiResponse;
import vn.edu.lms.community.dto.response.QuestionDetailResponse;
import vn.edu.lms.community.dto.response.QuestionSummaryResponse;
import vn.edu.lms.community.service.LessonQuestionService;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class LessonQuestionController {

    LessonQuestionService questionService;

    @PostMapping("/lessons/{lessonId}/qa/threads")
    public ResponseEntity<ApiResponse<QuestionDetailResponse>> createThread(
            @PathVariable UUID lessonId,
            @RequestHeader("X-User-Id") UUID studentId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody CreateQuestionRequest request) {

        QuestionDetailResponse response = questionService.createQuestion(lessonId, studentId, roles, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(response));
    }

    @GetMapping("/lessons/{lessonId}/qa/threads")
    public ResponseEntity<ApiResponse<Page<QuestionSummaryResponse>>> getLessonThreads(
            @PathVariable UUID lessonId,
            @RequestParam(required = false) Boolean isResolved,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Page<QuestionSummaryResponse> responsePage = questionService.getLessonThreads(lessonId, isResolved, keyword, pageable);
        return ResponseEntity.ok(ApiResponse.ok(responsePage));
    }

    @GetMapping("/qa/threads/{threadId}")
    public ResponseEntity<ApiResponse<QuestionDetailResponse>> getThreadDetail(
            @PathVariable UUID threadId) {

        QuestionDetailResponse response = questionService.getThreadDetail(threadId);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @PutMapping("/qa/threads/{threadId}")
    public ResponseEntity<ApiResponse<QuestionDetailResponse>> updateThread(
            @PathVariable UUID threadId,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody UpdateQuestionRequest request) {

        QuestionDetailResponse response = questionService.updateThread(threadId, userId, roles, request);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @DeleteMapping("/qa/threads/{threadId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> deleteThread(
            @PathVariable UUID threadId,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles) {

        questionService.deleteThread(threadId, userId, roles);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("message", "Thread deleted successfully")));
    }

    @PatchMapping("/instructor/qa/threads/{threadId}/pin")
    public ResponseEntity<ApiResponse<QuestionDetailResponse>> pinThread(
            @PathVariable UUID threadId,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody PinQuestionRequest request) {

        QuestionDetailResponse response = questionService.pinThread(threadId, userId, roles, request);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @PatchMapping("/qa/threads/{threadId}/resolve")
    public ResponseEntity<ApiResponse<QuestionDetailResponse>> resolveThread(
            @PathVariable UUID threadId,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody ResolveQuestionRequest request) {

        QuestionDetailResponse response = questionService.resolveThread(threadId, userId, roles, request);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
