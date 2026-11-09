# COMMUNITY & ENGAGEMENT SERVICE — API & EVENTS CHEATSHEET
## Bản Tra Cứu Nhanh Cho Lập Trình Viên & AI Subagents

> **Base URL:** `/api/v1` (Public qua Gateway) | `/internal` (Nội bộ giữa các microservices)  
> **Server Port:** `8085` (Container) / `8083` (Local Dev)  
> **Gateway Headers:** `X-User-Id: <UUID>`, `X-User-Roles: ROLE_STUDENT | ROLE_INSTRUCTOR | ROLE_ADMIN`  
> **RFC 7807 Format:** `application/problem+json`

---

## 1. Danh Mục REST APIs Tra Cứu Nhanh

| # | Method | Endpoint URI | Role yêu cầu | Request Body tóm tắt | Response Code |
|---|:---|:---|:---|:---|:---:|
| 1 | `POST` | `/api/v1/courses/{courseId}/reviews` | `ROLE_STUDENT` | `rating` (1..5), `comment` | 201 Created |
| 2 | `GET` | `/api/v1/courses/{courseId}/reviews` | Public | Query: `page`, `size`, `sort`, `rating` | 200 OK |
| 3 | `GET` | `/api/v1/courses/{courseId}/reviews/summary` | Public | *(None)* | 200 OK |
| 4 | `GET` | `/api/v1/courses/{courseId}/reviews/me` | `ROLE_STUDENT` | *(None)* | 200 OK |
| 5 | `PUT` | `/api/v1/courses/{courseId}/reviews/me` | `ROLE_STUDENT` | `rating` (1..5), `comment` | 200 OK |
| 6 | `DELETE`| `/api/v1/courses/{courseId}/reviews/me` | `ROLE_STUDENT` | *(None)* | 200 OK |
| 7 | `POST` | `/api/v1/lessons/{lessonId}/qa/threads` | `ROLE_STUDENT` | `courseId`, `title`, `content`, `videoTimestampSeconds` | 201 Created |
| 8 | `GET` | `/api/v1/lessons/{lessonId}/qa/threads` | Public | Query: `page`, `size`, `isResolved`, `keyword` | 200 OK |
| 9 | `GET` | `/api/v1/qa/threads/{threadId}` | Public | *(None)* (Trả về kèm cây câu trả lời lồng nhau) | 200 OK |
| 10| `PUT` | `/api/v1/qa/threads/{threadId}` | Tác giả | `title`, `content` | 200 OK |
| 11| `DELETE`| `/api/v1/qa/threads/{threadId}` | Tác giả/Admin | *(None)* | 200 OK |
| 12| `POST` | `/api/v1/qa/threads/{threadId}/answers` | Student/Ins | `parentId` (nullable), `content` | 201 Created |
| 13| `PUT` | `/api/v1/qa/answers/{answerId}` | Tác giả | `content` | 200 OK |
| 14| `DELETE`| `/api/v1/qa/answers/{answerId}` | Tác giả/Admin | *(None)* | 200 OK |
| 15| `PATCH`| `/api/v1/instructor/qa/threads/{threadId}/pin` | `ROLE_INSTRUCTOR` | `isPinned: true/false` | 200 OK |
| 16| `PATCH`| `/api/v1/qa/threads/{threadId}/resolve` | Student/Ins | `isResolved: true/false` | 200 OK |
| 17| `POST` | `/api/v1/instructor/courses/{courseId}/announcements` | `ROLE_INSTRUCTOR` | `title`, `content` | 201 Created |
| 18| `GET` | `/api/v1/courses/{courseId}/announcements` | Public | Query: `page`, `size` | 200 OK |
| 19| `GET` | `/api/v1/courses/{courseId}/announcements/{id}` | Public | *(None)* | 200 OK |
| 20| `PUT` | `/api/v1/instructor/courses/{courseId}/announcements/{id}` | `ROLE_INSTRUCTOR` | `title`, `content` | 200 OK |
| 21| `DELETE`| `/api/v1/instructor/courses/{courseId}/announcements/{id}` | `ROLE_INSTRUCTOR` | *(None)* | 200 OK |
| 22| `GET` | `/internal/reviews/courses/{courseId}/breakdown` | Internal Feign | *(None)* | 200 OK |

---

## 2. Chi Tiết Payloads Mẫu

### 2.1. Phân hệ Reviews

#### `POST /api/v1/courses/{courseId}/reviews`
* **Request:**
  ```json
  {
    "rating": 5,
    "comment": "Khóa học rất xuất sắc, thực hành rõ ràng!"
  }
  ```
* **Response (201 Created):**
  ```json
  {
    "success": true,
    "data": {
      "id": "7b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb01",
      "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
      "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "rating": 5,
      "comment": "Khóa học rất xuất sắc, thực hành rõ ràng!",
      "isEdited": false,
      "createdAt": "2026-09-18T08:30:00Z"
    }
  }
  ```

#### `GET /api/v1/courses/{courseId}/reviews/summary`
* **Response (200 OK):**
  ```json
  {
    "success": true,
    "data": {
      "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
      "averageRating": 4.8,
      "totalReviews": 128,
      "breakdown": {
        "star5Count": 98,
        "star4Count": 20,
        "star3Count": 6,
        "star2Count": 3,
        "star1Count": 1
      },
      "breakdownPercent": {
        "star5Percent": 76.6,
        "star4Percent": 15.6,
        "star3Percent": 4.7,
        "star2Percent": 2.3,
        "star1Percent": 0.8
      }
    }
  }
  ```

---

### 2.2. Phân hệ Diễn Đàn Hỏi Đáp (Threaded Q&A)

#### `POST /api/v1/lessons/{lessonId}/qa/threads`
* **Request:**
  ```json
  {
    "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
    "title": "Lỗi kết nối RabbitMQ khi chạy Docker Compose",
    "content": "Thầy cho em hỏi tại sao container báo lỗi connection refused ở port 5672?",
    "videoTimestampSeconds": 165
  }
  ```

#### `GET /api/v1/qa/threads/{threadId}` (Chi tiết câu hỏi & Cây trả lời lồng nhau)
* **Response (200 OK):**
  ```json
  {
    "success": true,
    "data": {
      "id": "8a1deb4d-3b7d-4bad-9bdd-2b0d7b3dca10",
      "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
      "lessonId": "7e1a2b3c-4d5e-6f7a-8b9c-0d1e2f3a4b5d",
      "authorId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "authorName": "Trần Thị B",
      "authorAvatarUrl": "https://storage.lms.com/lms-public-assets/avatars/user-02.jpg",
      "title": "Lỗi kết nối RabbitMQ khi chạy Docker Compose",
      "content": "Thầy cho em hỏi tại sao container báo lỗi connection refused...",
      "videoTimestampSeconds": 165,
      "isPinned": true,
      "isResolved": true,
      "resolvedAt": "2026-09-18T09:10:00Z",
      "createdAt": "2026-09-18T08:45:00Z",
      "answers": [
        {
          "id": "5c1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb20",
          "parentId": null,
          "authorId": "999e4567-e89b-12d3-a456-426614174000",
          "authorName": "ThS. Tô Hoàng Phi",
          "authorRole": "ROLE_INSTRUCTOR",
          "isInstructorAnswer": true,
          "content": "Chào em, trong Docker network em phải dùng tên container rabbitmq nhé.",
          "createdAt": "2026-09-18T09:00:00Z",
          "replies": [
            {
              "id": "6d1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb21",
              "parentId": "5c1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb20",
              "authorId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
              "authorName": "Trần Thị B",
              "authorRole": "ROLE_STUDENT",
              "isInstructorAnswer": false,
              "content": "Dạ em cảm ơn thầy nhiều ạ!",
              "createdAt": "2026-09-18T09:05:00Z",
              "replies": []
            }
          ]
        }
      ]
    }
  }
  ```

---

### 2.3. Phân hệ Bản Tin Thông Báo (Announcements)

#### `POST /api/v1/instructor/courses/{courseId}/announcements`
* **Request:**
  ```json
  {
    "title": "Cập nhật tài liệu thực hành Chương 4 & Q&A trực tuyến cuối tuần",
    "content": "Chào các bạn học viên, Thầy đã bổ sung tài liệu mới. Tối Thứ 7 lúc 20:00 sẽ có livestream giải đáp nhé!"
  }
  ```

---

### 2.4. Phân hệ Internal Cho BFF (`UC-INS-10`)

#### `GET /internal/reviews/courses/{courseId}/breakdown`
* **Response (200 OK):**
  ```json
  {
    "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
    "ratingAvg": 4.85,
    "totalReviews": 128,
    "starBreakdown": {
      "5": 98,
      "4": 20,
      "3": 6,
      "2": 3,
      "1": 1
    },
    "recentReviews": [
      {
        "reviewId": "7b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb01",
        "studentName": "Nguyễn Văn A",
        "rating": 5,
        "commentSnippet": "Khóa học rất chi tiết...",
        "createdAt": "2026-09-18T08:30:00Z"
      }
    ]
  }
  ```

---

## 3. Danh Mục Sự Kiện Miền RabbitMQ

* **Exchange:** `lms.events` (Topic Exchange, durable = true)
* **Envelope chuẩn 7 trường:** `eventId`, `eventType`, `occurredAt`, `producer`, `version`, `correlationId`, `payload`.

| Routing Key | Event Type | Producer | Consumers | Ý nghĩa |
| :--- | :--- | :--- | :--- | :--- |
| `community.review.posted` | `COURSE_REVIEWED` | `community-service` | `course-service`, `notification-service` | Học viên tạo mới, sửa hoặc xóa review |
| `community.qa.question_posted` | `QA_QUESTION_POSTED` | `community-service` | `notification-service` | Học viên gửi câu hỏi thảo luận mới |
| `community.qa.answer_posted` | `QA_ANSWER_POSTED` | `community-service` | `notification-service` | Có phản hồi vào bài học |
| `community.announcement.posted`| `ANNOUNCEMENT_POSTED`| `community-service` | `notification-service` | Giảng viên phát bản tin cho toàn khóa |

---

## 4. Hợp Đồng Feign Clients Cần Gọi Đi

```java
// Course Service Status Check
@GetMapping("/internal/courses/{courseId}/status")
CourseInternalResponse getCourseStatus(@PathVariable("courseId") UUID courseId);
// Yêu cầu: status == "PUBLISHED"

// Enrollment Service Active Check
@GetMapping("/internal/enrollments/check")
EnrollmentCheckResponse checkEnrollment(
    @RequestParam("studentId") UUID studentId,
    @RequestParam("courseId") UUID courseId
);
// Yêu cầu: isEnrolled == true && enrollmentStatus == "ACTIVE"
```

---

## 5. Từ Điển Mã Lỗi RFC 7807

```json
{
  "type": "https://api.lms.com/errors/community/already-reviewed",
  "title": "Review Already Exists",
  "status": 409,
  "detail": "Bạn đã đánh giá khóa học này. Vui lòng sử dụng tính năng cập nhật để sửa nhận xét.",
  "instance": "/api/v1/courses/9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d/reviews"
}
```

* `NOT_ENROLLED` (403): Chưa ghi danh hoặc trạng thái không ACTIVE.
* `COURSE_NOT_PUBLISHED` (403): Khóa học chưa phát hành.
* `ALREADY_REVIEWED` (409): Đã có đánh giá trước đó.
* `INVALID_RATING_VALUE` (400): Rating ngoài khoảng 1..5.
* `FORBIDDEN_OPERATION` (403): Sai chủ sở hữu hoặc không phải giảng viên.
* `RESOURCE_NOT_FOUND` (404): Không tìm thấy ID.
* `COURSE_SERVICE_UNAVAILABLE` (503): Lỗi Feign call Course Service.
* `ENROLLMENT_SERVICE_UNAVAILABLE` (503): Lỗi Feign call Enrollment Service.
