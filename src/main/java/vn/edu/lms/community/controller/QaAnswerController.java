package vn.edu.lms.community.controller;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.lms.community.dto.request.CreateAnswerRequest;
import vn.edu.lms.community.dto.request.UpdateAnswerRequest;
import vn.edu.lms.community.dto.response.AnswerResponse;
import vn.edu.lms.community.dto.response.ApiResponse;
import vn.edu.lms.community.service.QaAnswerService;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/qa")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class QaAnswerController {

    QaAnswerService answerService;

    @PostMapping("/threads/{threadId}/answers")
    public ResponseEntity<ApiResponse<AnswerResponse>> postAnswer(
            @PathVariable UUID threadId,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody CreateAnswerRequest request) {

        AnswerResponse response = answerService.createAnswer(threadId, userId, roles, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(response));
    }

    @PutMapping("/answers/{answerId}")
    public ResponseEntity<ApiResponse<AnswerResponse>> updateAnswer(
            @PathVariable UUID answerId,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody UpdateAnswerRequest request) {

        AnswerResponse response = answerService.updateAnswer(answerId, userId, roles, request);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @DeleteMapping("/answers/{answerId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> deleteAnswer(
            @PathVariable UUID answerId,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles) {

        answerService.deleteAnswer(answerId, userId, roles);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("message", "Answer deleted successfully")));
    }
}
