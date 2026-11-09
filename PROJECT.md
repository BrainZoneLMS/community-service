# Project: community-service

## Architecture
`community-service` is a headless, reactive RESTful microservice built on Java 21 LTS, Spring Boot 3.3.4, and PostgreSQL 16 (`community_db`). Concurrency is powered by Project Loom Virtual Threads (`spring.threads.virtual.enabled=true`).

### Core Data Flow & Boundaries
1. **Gateway Ingestion**: Identity and authorization are injected via standard Gateway HTTP headers (`X-User-Id`, `X-User-Roles`). The service is completely decoupled from authentication storage.
2. **Synchronous Validation (OpenFeign)**:
   - `CourseClient`: Validates course publication status (`/internal/courses/{id}/status`) and instructor ownership.
   - `EnrollmentClient`: Validates active student enrollment (`/internal/enrollments/check?studentId=...&courseId=...`).
   - Resilience4j Circuit Breaker enforces **Dual Strategy**:
     - *Fail-Closed*: On mutating calls (reviews, Q&A threads, announcements), upstream failure immediately triggers RFC 7807 HTTP 503 (`COURSE_SERVICE_UNAVAILABLE` or `ENROLLMENT_SERVICE_UNAVAILABLE`).
     - *Fail-Open*: On public read calls, gracefully degrade where acceptable.
3. **Transactional Outbox & Event Publishing**:
   - Mutations atomically insert event records into `outbox_events` in the same PostgreSQL transaction.
   - `OutboxPublisherService` runs on a 5000ms schedule, querying the top 50 `PENDING` events via partial index `idx_outbox_events_pending`, and publishing them to RabbitMQ topic exchange `lms.events` using an `ObjectProvider<RabbitTemplate>` (decoupled for broker-less testing).
4. **RFC 7807 Error Handling**:
   - `GlobalExceptionHandler` standardizes all exceptions into `org.springframework.http.ProblemDetail` (`application/problem+json`) with standard type URIs, timestamps, paths, and rule/error codes.

---

## Feature Inventory

| # | Feature | Description | Milestone | Source |
|---|---------|-------------|-----------|--------|
| 1 | Baseline Compilation & Package Restructuring | Fix syntax errors in `CreateReviewRequest`, fix method calls in `CourseReviewService`, relocate `CourseReviewMapper` to `vn.edu.lms.community.mapper`, remove stray shortcut `src/main/edu.lnk` | M1 | Survey |
| 2 | RFC 7807 Problem Details Handler | Implement standardized ProblemDetail handler for 10 error types (`INVALID_RATING_VALUE`, `NOT_ENROLLED`, `COURSE_NOT_PUBLISHED`, `ALREADY_REVIEWED`, `FORBIDDEN_OPERATION`, `RESOURCE_NOT_FOUND`, `COURSE_SERVICE_UNAVAILABLE`, `ENROLLMENT_SERVICE_UNAVAILABLE`, `VALIDATION_FAILED`, `UNAUTHORIZED`) | M1 | Survey |
| 3 | Feign Clients & Resilience4j Circuit Breakers | Implement `CourseClient` & `EnrollmentClient` with Dual Strategy fallbacks (Fail-Closed on write, Fail-Open on read) | M1 | Survey |
| 4 | Transactional Outbox Engine | Implement `OutboxEventRepository`, `ConsumedEventRepository`, and `OutboxPublisherService` with 5000ms polling, batch size 50, and RabbitMQ publishing | M1 | Survey |
| 5 | Post Course Review | `POST /api/v1/courses/{courseId}/reviews`: 1-5 integer star rating, active enrollment check, 1-review-per-student check, emit `COURSE_REVIEWED` outbox event | M2 | Survey |
| 6 | Get Course Reviews (Paginated) | `GET /api/v1/courses/{courseId}/reviews`: Paginated list of active reviews with student details and sorting | M2 | Survey |
| 7 | Get Course Review Summary | `GET /api/v1/courses/{courseId}/reviews/summary`: Average rating rounded to 1 decimal place, total review count, 1-5 star distribution count | M2 | Survey |
| 8 | Get Current User Review | `GET /api/v1/courses/{courseId}/reviews/me`: Retrieve authenticated student's active review for course | M2 | Survey |
| 9 | Update Current User Review | `PUT /api/v1/courses/{courseId}/reviews/me`: Update rating & comment, emit updated review outbox event | M2 | Survey |
| 10 | Delete Current User Review | `DELETE /api/v1/courses/{courseId}/reviews/me`: Soft-delete current review (`is_deleted = true`) | M2 | Survey |
| 11 | Internal Course Rating Breakdown | `GET /internal/reviews/courses/{courseId}/breakdown`: Internal service endpoint returning rating aggregates for BFF/course-service | M2 | Survey |
| 12 | Create Question Thread | `POST /api/v1/lessons/{lessonId}/qa/threads`: Create question thread tied to lesson, validate videoTimestampSeconds >= 0, course published, emit `QA_QUESTION_POSTED` event | M3 | Survey |
| 13 | Get Lesson Question Threads | `GET /api/v1/lessons/{lessonId}/qa/threads`: Paginated question threads for lesson, pinned threads on top | M3 | Survey |
| 14 | Get Thread Details & Nested Answers | `GET /api/v1/qa/threads/{threadId}`: Complete thread details with 2-tier answer tree (root answers and nested replies) | M3 | Survey |
| 15 | Update Question Thread | `PUT /api/v1/qa/threads/{threadId}`: Update title & content; author only | M3 | Survey |
| 16 | Delete Question Thread | `DELETE /api/v1/qa/threads/{threadId}`: Author or Admin; if answers exist, soft-delete with continuity text `[Bình luận này đã bị xóa bởi tác giả]` | M3 | Survey |
| 17 | Post Thread Answer | `POST /api/v1/qa/threads/{threadId}/answers`: Post answer (root or reply to root answer, max depth 2), author role `ROLE_STUDENT` or `ROLE_INSTRUCTOR`, emit `QA_ANSWER_POSTED` event | M3 | Survey |
| 18 | Update Thread Answer | `PUT /api/v1/qa/answers/{answerId}`: Update answer content; author only | M3 | Survey |
| 19 | Delete Thread Answer | `DELETE /api/v1/qa/answers/{answerId}`: Author or Admin; if replies exist, soft-delete with continuity text | M3 | Survey |
| 20 | Pin/Unpin Question Thread | `PATCH /api/v1/instructor/qa/threads/{threadId}/pin`: Toggle pinned state; instructor of course or Admin only | M3 | Survey |
| 21 | Resolve/Unresolve Question Thread | `PATCH /api/v1/qa/threads/{threadId}/resolve`: Toggle resolved state; thread author, instructor, or Admin | M3 | Survey |
| 22 | Create Course Announcement | `POST /api/v1/instructor/courses/{courseId}/announcements`: Create announcement; course instructor or Admin only, emit `ANNOUNCEMENT_POSTED` event | M4 | Survey |
| 23 | Get Course Announcements | `GET /api/v1/courses/{courseId}/announcements`: Paginated announcements for course, newest first | M4 | Survey |
| 24 | Get Announcement Details | `GET /api/v1/courses/{courseId}/announcements/{id}`: Detailed view of single announcement | M4 | Survey |
| 25 | Update Course Announcement | `PUT /api/v1/instructor/courses/{courseId}/announcements/{id}`: Update title/content; instructor or Admin only | M4 | Survey |
| 26 | Delete Course Announcement | `DELETE /api/v1/instructor/courses/{courseId}/announcements/{id}`: Soft-delete announcement; instructor or Admin only | M4 | Survey |
| 27 | Bruno API Test Collections | Complete Bruno OpenCollection `.yml` test suite under `docs/community-api/` covering all 22 endpoints, positive & negative flows, headers, and Chai assertions | E2E Track | Survey |
| 28 | Comprehensive Integration & MockMvc Test Suite | Opaque-box Spring MockMvc automated test suite covering Tiers 1-4 across all 22 endpoints | E2E Track | Survey |
| 29 | 100% E2E Pass & Coverage Hardening | Run 100% E2E test suite (Tiers 1-4) until passing, followed by Tier 5 white-box adversarial stress testing | M5 | Survey |

---

## Milestones

| # | Name | Scope | Dependencies | Status |
|---|------|-------|-------------|--------|
| M1 | Core Infrastructure & Common Foundations | Features #1, #2, #3, #4 (Compile fixes, package restructure, RFC 7807 handler, Outbox engine, Feign clients with Resilience4j fallbacks) | none | DONE (32/32 unit tests pass, Clean Audit, Gate PASS) |
| M2 | Course Reviews Domain | Features #5, #6, #7, #8, #9, #10, #11 (7 Review endpoints, aggregations, 1-per-student invariant, Outbox event) | M1 | DONE (28/28 tests pass, 4 commits, handoff delivered) |
| M3 | Lesson Threaded Q&A Domain | Features #12, #13, #14, #15, #16, #17, #18, #19, #20, #21 (10 Q&A endpoints, 2-tier tree, pin/resolve, soft-delete continuity, Outbox events) | M1 | DONE (28/28 tests pass, commit 11b5d2e, handoff delivered) |
| M4 | Course Announcements Domain | Features #22, #23, #24, #25, #26 (5 Announcement endpoints, instructor ownership/admin checks, Outbox event) | M1 | DONE (12/12 tests pass, commit cf5ba8b, handoff delivered) |
| E2E | E2E Testing Track | Features #27, #28 (Bruno OpenCollection test files under `docs/community-api/` + MockMvc E2E tests, publishes `TEST_READY.md`) | none (Parallel) | DONE (TEST_INFRA.md, 38 Bruno tests, MockMvc suites, TEST_READY.md) |
| M5 | Final E2E Integration & Adversarial Hardening | Feature #29 (Phase 1: Pass 100% E2E test suite Tiers 1-4; Phase 2: Tier 5 adversarial stress testing) | M2, M3, M4, E2E | DONE (99/99 automated tests passed, 18 adversarial scenarios confirmed, Clean Audit, Gate PASS) |

---

## Interface Contracts

### Gateway Headers ↔ Controllers & Services
- `X-User-Id`: UUID string representing authenticated user id.
- `X-User-Roles`: Comma-separated or string role representation containing `ROLE_STUDENT`, `ROLE_INSTRUCTOR`, `ROLE_ADMIN`.
- Extracted in controllers via `@RequestHeader("X-User-Id") UUID userId` and `@RequestHeader(value = "X-User-Roles", required = false) String roles`.

### Inter-Service Feign Clients
- `CourseClient`:
  - `GET /internal/courses/{courseId}/status` -> Returns `CourseStatusResponse(UUID courseId, String status, UUID instructorId)`
  - `GET /internal/courses/{courseId}` -> Returns `CourseInternalResponse(UUID id, String title, UUID instructorId, String status)`
  - Fallback: `CourseClientFallback` logs warning. Mutating services check status and throw `ServiceUnavailableException(COURSE_SERVICE_UNAVAILABLE)` if client returns null/fallback.
- `EnrollmentClient`:
  - `GET /internal/enrollments/check?studentId={studentId}&courseId={courseId}` -> Returns `EnrollmentCheckResponse(UUID studentId, UUID courseId, boolean enrolled, String status)`
  - Fallback: `EnrollmentClientFallback` logs warning. Write operations throw `ServiceUnavailableException(ENROLLMENT_SERVICE_UNAVAILABLE)` if enrollment status cannot be confirmed.

### Transactional Outbox Contract
- Standard 7-field JSON envelope published to exchange `lms.events`:
  - `eventId`: UUID
  - `eventType`: `COURSE_REVIEWED`, `QA_QUESTION_POSTED`, `QA_ANSWER_POSTED`, `ANNOUNCEMENT_POSTED`
  - `timestamp`: ISO-8601 UTC
  - `aggregateType`: `COURSE_REVIEW`, `QA_THREAD`, `QA_ANSWER`, `COURSE_ANNOUNCEMENT`
  - `aggregateId`: UUID string
  - `payload`: Event-specific JSON payload
  - `traceId`: String trace identifier

---

## Code Layout

- `src/main/java/vn/edu/lms/community/`
  - `client/`: OpenFeign interfaces (`CourseClient`, `EnrollmentClient`) and fallback implementations (`CourseClientFallback`, `EnrollmentClientFallback`)
  - `config/`: Application, Feign, RabbitMQ, and Resilience4j configuration
  - `controller/`: REST controllers (`CourseReviewController`, `LessonQuestionController`, `QaAnswerController`, `AnnouncementController`, `CourseReviewInternalController`)
  - `domain/`: JPA entities (`CourseReview`, `LessonQuestion`, `QaAnswer`, `Announcement`, `OutboxEvent`, `ConsumedEvent`)
  - `dto/`: Request and Response records grouped by domain
  - `exception/`: Domain exceptions and `GlobalExceptionHandler`
  - `mapper/`: MapStruct mappers (`CourseReviewMapper`, `LessonQuestionMapper`, `AnnouncementMapper`)
  - `repository/`: Spring Data JPA repositories (`CourseReviewRepository`, `LessonQuestionRepository`, `QaAnswerRepository`, `AnnouncementRepository`, `OutboxEventRepository`, `ConsumedEventRepository`)
  - `service/`: Service interfaces and implementations (`CourseReviewService`, `LessonQuestionService`, `QaAnswerService`, `AnnouncementService`, `OutboxPublisherService`)
  - `util/`: Security/Role extraction helper utilities
- `src/main/resources/`
  - `application.yml`: Configuration for database, virtual threads, Feign, Resilience4j, and RabbitMQ
  - `db/migration/`: Flyway migration scripts
- `docs/community-api/`: Bruno OpenCollection `.yml` test suite
- `src/test/java/vn/edu/lms/community/`: Unit and MockMvc integration tests
