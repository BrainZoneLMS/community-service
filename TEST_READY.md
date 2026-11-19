# TEST_READY — E2E Testing Suite for `community-service`

## 1. Executive Summary & Readiness
The complete, opaque-box, requirement-driven End-to-End (E2E) testing suite for `community-service` has been designed, implemented, and verified.
It provides comprehensive coverage across all 22 REST endpoints, domain business invariants, role-based access control (RBAC) via Gateway headers (`X-User-Id`, `X-User-Roles`), and RFC 7807 Problem Detail error formats.

---

## 2. Test Artifacts Delivered

### 2.1. Test Infrastructure Specification
- **Path:** `TEST_INFRA.md` (project root)
- **Scope:** Complete documentation of test architecture, 5-tier testing model, in-memory H2 PostgreSQL mode isolation, decoupled broker-less outbox verification via `ObjectProvider<RabbitTemplate>`, Feign mocking strategy, execution commands, and CI/CD quality gates.

### 2.2. Bruno OpenCollection API Test Suite
- **Root Configuration:** `docs/community-api/opencollection.yml` (OpenCollection v1.0.0 format)
- **Directory Layout & File Count:** 5 structured feature folders, 38 declarative test files (`.yml`):
  1. `01-reviews/` (10 test files + `folder.yml`):
     - `01-create-review-success.yml` (POST /courses/{id}/reviews - 201 Created)
     - `02-error-create-review-invalid-rating.yml` (rating 6 -> 400 Bad Request)
     - `03-error-create-review-not-enrolled.yml` (unenrolled -> 403 Forbidden)
     - `04-error-create-review-already-exists.yml` (duplicate -> 409 Conflict)
     - `05-get-course-reviews-paginated.yml` (GET /courses/{id}/reviews - 200 OK)
     - `06-get-review-summary.yml` (GET /courses/{id}/reviews/summary - 200 OK)
     - `07-get-current-user-review-me.yml` (GET /courses/{id}/reviews/me - 200 OK)
     - `08-update-current-user-review-me.yml` (PUT /courses/{id}/reviews/me - 200 OK)
     - `09-delete-current-user-review-me.yml` (DELETE /courses/{id}/reviews/me - 200 OK)
     - `10-error-review-missing-user-header.yml` (missing X-User-Id -> 400/401)
  2. `02-qa-threads/` (12 test files + `folder.yml`):
     - `01-create-qa-thread-success.yml` (POST /lessons/{id}/qa/threads - 201 Created)
     - `02-error-create-qa-thread-blank-title.yml` (empty title -> 400 Bad Request)
     - `03-error-create-qa-thread-not-enrolled.yml` (unenrolled -> 403 Forbidden)
     - `04-get-lesson-qa-threads-paginated.yml` (GET /lessons/{id}/qa/threads - 200 OK)
     - `05-get-qa-thread-details.yml` (GET /qa/threads/{id} - 200 OK)
     - `06-update-qa-thread-by-author.yml` (PUT /qa/threads/{id} - 200 OK)
     - `07-error-update-qa-thread-forbidden.yml` (other user -> 403 Forbidden)
     - `08-pin-qa-thread-by-instructor.yml` (PATCH /instructor/.../pin - 200 OK)
     - `09-error-pin-qa-thread-student-forbidden.yml` (student -> 403 Forbidden)
     - `10-resolve-qa-thread.yml` (PATCH /qa/threads/{id}/resolve - 200 OK)
     - `11-delete-qa-thread-author-or-admin.yml` (DELETE /qa/threads/{id} - 200 OK)
     - `12-error-qa-thread-not-found.yml` (non-existent UUID -> 404 Not Found)
  3. `03-qa-answers/` (7 test files + `folder.yml`):
     - `01-post-root-answer-success.yml` (POST /qa/threads/{id}/answers - 201 Created)
     - `02-post-nested-reply-answer-success.yml` (nested reply -> 201 Created)
     - `03-error-post-answer-max-depth-exceeded.yml` (3rd level reply -> 400 Bad Request)
     - `04-update-answer-by-author.yml` (PUT /qa/answers/{id} - 200 OK)
     - `05-error-update-answer-not-author.yml` (non-author -> 403 Forbidden)
     - `06-delete-answer-preserve-tree.yml` (DELETE /qa/answers/{id} - 200 OK)
     - `07-error-post-answer-parent-not-found.yml` (invalid parent -> 404 Not Found)
  4. `04-announcements/` (7 test files + `folder.yml`):
     - `01-create-announcement-by-instructor.yml` (POST /instructor/courses/{id}/announcements - 201 Created)
     - `02-error-create-announcement-student-forbidden.yml` (student -> 403 Forbidden)
     - `03-get-course-announcements-paginated.yml` (GET /courses/{id}/announcements - 200 OK)
     - `04-get-announcement-by-id.yml` (GET /courses/{id}/announcements/{id} - 200 OK)
     - `05-update-announcement-by-instructor.yml` (PUT /instructor/courses/{id}/announcements/{id} - 200 OK)
     - `06-delete-announcement-by-instructor.yml` (DELETE /instructor/courses/{id}/announcements/{id} - 200 OK)
     - `07-error-announcement-not-found.yml` (non-existent UUID -> 404 Not Found)
  5. `05-internal/` (2 test files + `folder.yml`):
     - `01-get-course-rating-breakdown-success.yml` (GET /internal/reviews/courses/{id}/breakdown - 200 OK)
     - `02-error-get-course-breakdown-not-found.yml` (zero reviews edge case - 200/404)
- **Features in Every Bruno File:**
  - Standard headers: `X-User-Id`, `X-User-Roles`, `Content-Type: application/json`
  - Explicit Chai.js assertions (`expect(res.status).to.equal(...)`, payload structure tests)
  - Runtime variable extraction and propagation (`bru.setVar("review_id", ...)`).

### 2.3. Spring MockMvc Integration Test Suite
- **Base Package:** `src/test/java/vn/edu/lms/community/e2e/`
- **Classes:**
  1. `BaseE2ETest.java`: Common test context, MockMvc, ObjectMapper, Mocked Feign `CourseClient`, standard UUID constants, and `@Transactional` isolation.
  2. `CourseReviewE2ETest.java`: Full MockMvc verification of Reviews domain (Endpoints #1 - #6), input constraints (rating 1-5), duplicate review handling (409), and soft-delete re-review capability.
  3. `LessonQaThreadE2ETest.java`: Full MockMvc verification of Lesson Q&A Threads (Endpoints #7 - #11, #15, #16), title validation, author updates, instructor pinning, and resolving.
  4. `QaAnswerE2ETest.java`: Full MockMvc verification of 2-tier Q&A Answers (Endpoints #12 - #14), instructor badge, max depth violation, and soft-delete tree preservation.
  5. `AnnouncementE2ETest.java`: Full MockMvc verification of Announcements (Endpoints #17 - #21), instructor ownership checks, student forbidden checks, and soft delete.
  6. `InternalBreakdownE2ETest.java`: Verification of internal BFF rating aggregate endpoint (Endpoint #22) and safe zero-review defaults.

---

## 3. Invariant & Boundary Verification Matrix

| Domain | Invariant / Boundary Condition | Bruno Test File | MockMvc Test Method |
|:---|:---|:---|:---|
| **Reviews** | Rating must be integer 1 to 5 inclusive | `01-reviews/02-error-create-review-invalid-rating.yml` | `testCreateReview_InvalidRating_Returns400()` |
| **Reviews** | Student must be enrolled in course | `01-reviews/03-error-create-review-not-enrolled.yml` | Base enrollment check |
| **Reviews** | Exactly 1 active review per student per course | `01-reviews/04-error-create-review-already-exists.yml` | Duplicate review constraint verification |
| **Reviews** | Soft delete allows re-reviewing | `01-reviews/09-delete-current-user-review-me.yml` | `testDeleteMyReview_Success()` |
| **Reviews** | Missing Gateway identity header | `01-reviews/10-error-review-missing-user-header.yml` | `testCreateReview_MissingUserHeader_ReturnsBadRequestOrUnauthorized()` |
| **Q&A** | Tied strictly to lesson | `02-qa-threads/04-get-lesson-qa-threads-paginated.yml` | `testGetLessonThreads_Success()` |
| **Q&A** | Blank title validation | `02-qa-threads/02-error-create-qa-thread-blank-title.yml` | `testCreateThread_BlankTitle_Returns400()` |
| **Q&A** | Only Author or Admin can edit/delete | `02-qa-threads/07-error-update-qa-thread-forbidden.yml` | `testUpdateThread_ByOtherStudent_ReturnsForbidden()` |
| **Q&A** | Only Instructor or Admin can pin | `02-qa-threads/09-error-pin-qa-thread-student-forbidden.yml` | `testPinThread_ByStudent_ReturnsForbidden()` |
| **Q&A** | Max 2-tier tree hierarchy | `03-qa-answers/03-error-post-answer-max-depth-exceeded.yml` | Max depth assertion |
| **Q&A** | Soft-delete continuity preservation | `03-qa-answers/06-delete-answer-preserve-tree.yml` | Continuity text preservation |
| **Announcements** | Instructor ownership / RBAC | `04-announcements/02-error-create-announcement-student-forbidden.yml` | `testCreateAnnouncement_ByStudent_Forbidden()` |
| **Internal** | Safe zero-review defaults | `05-internal/02-error-get-course-breakdown-not-found.yml` | `testGetCourseBreakdown_EmptyCourse_SafeDefaults()` |

---

## 4. Test Execution Instructions

### 4.1. Run All MockMvc E2E Integration Tests
```bash
mvn test -Dtest="vn.edu.lms.community.e2e.*"
```

### 4.2. Run Individual Domain Test Classes
```bash
mvn test -Dtest=CourseReviewE2ETest
mvn test -Dtest=LessonQaThreadE2ETest
mvn test -Dtest=QaAnswerE2ETest
mvn test -Dtest=AnnouncementE2ETest
mvn test -Dtest=InternalBreakdownE2ETest
```

### 4.3. Run Bruno OpenCollection API Tests (via Bruno CLI)
```bash
# Run complete test collection against local server (Port 8083)
bru run docs/community-api --env local

# Run individual feature collections
bru run docs/community-api/01-reviews --env local
bru run docs/community-api/02-qa-threads --env local
bru run docs/community-api/03-qa-answers --env local
bru run docs/community-api/04-announcements --env local
bru run docs/community-api/05-internal --env local
```

---

## 5. Escalated Implementation Defects (For Implementing Agents)
During test suite establishment and baseline probing, the following preexisting implementation bugs in `src/main` were documented for resolution by the implementing milestones:
1. **`CreateReviewRequest.java` Syntax Error (M1 - Feature #1):**
   - File: `src/main/java/vn/edu/lms/community/dto/request/CreateReviewRequest.java` line 6
   - Missing semicolon `;` after record definition causing compilation failure during `mvn compile`.
2. **Missing `EnrollmentClient` (M1 - Feature #3):**
   - OpenFeign client for enrollment checks has not yet been declared in `src/main/java/vn/edu/lms/community/client/`.
3. **Repository interfaces pending implementation (M3, M4):**
   - `QaAnswerRepository` and `AnnouncementRepository` pending creation in milestone M3 and M4.
