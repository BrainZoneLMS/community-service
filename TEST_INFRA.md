# Test Infrastructure Specification — `community-service`

## 1. Executive Summary & Purpose
This document defines the comprehensive test infrastructure, verification strategy, test tiers, and execution standards for `community-service` (Port: `8083` Local / `8085` Container).
It provides an opaque-box, requirement-driven testing architecture that validates all 22 REST endpoints, domain invariants, role-based access control (RBAC) via Gateway headers, transactional outbox publishing, Feign inter-service client circuit breakers, and RFC 7807 problem details error responses.

---

## 2. Test Architecture & Tiers

```
+-------------------------------------------------------------------------+
|                  Tier 5: Bruno OpenCollection API Contract Tests         |
|  (Opaque-box HTTP contract execution, Chai.js assertions, bru.setVar)    |
+-------------------------------------------------------------------------+
                                    |
                                    v
+-------------------------------------------------------------------------+
|             Tier 4: Spring MockMvc E2E Integration Test Suite            |
|    (Full HTTP request/response cycle, WebMvc + Service + JPA + H2 DB)   |
+-------------------------------------------------------------------------+
                                    |
                                    v
+-------------------------------------------------------------------------+
|         Tier 3: Service Layer & Circuit Breaker / Outbox Tests          |
| (Transactional boundary, Resilience4j fail-closed, Outbox event queues) |
+-------------------------------------------------------------------------+
                                    |
                                    v
+-------------------------------------------------------------------------+
|           Tier 2: Persistence & JPA Repository Integration Tests        |
|    (H2 PostgreSQL compatibility, composite queries, soft-delete filters) |
+-------------------------------------------------------------------------+
                                    |
                                    v
+-------------------------------------------------------------------------+
|               Tier 1: Domain Entities & Mapping Unit Tests              |
|        (Lombok builders, MapStruct mappers, DTO validation rules)       |
+-------------------------------------------------------------------------+
```

### Tier Breakdown
- **Tier 1 (Unit & DTO Mapping):** Fast in-memory unit tests verifying domain entity state transitions, Bean Validation constraints (`@Min`, `@Max`, `@NotNull`, `@Size`), and MapStruct DTO converters.
- **Tier 2 (Repository & Persistence):** Spring Data JPA integration tests verifying query derivation, sorting, pagination, and partial filtering on H2 in PostgreSQL mode (`MODE=PostgreSQL`).
- **Tier 3 (Service & Resilience):** Component tests validating business rules (1 review per student, 2-tier Q&A tree), Resilience4j circuit breaker fail-closed fallbacks (HTTP 503 on service failure), and Outbox event persistence (`outbox_events`).
- **Tier 4 (MockMvc E2E Integration):** End-to-end HTTP request-response integration tests under `src/test/java/vn/edu/lms/community/e2e/` utilizing Spring Boot MockMvc, verifying full serialization, HTTP status codes, security header extraction (`X-User-Id`, `X-User-Roles`), and RFC 7807 Problem Detail responses.
- **Tier 5 (Bruno OpenCollection API Suite):** Production-grade declarative API test suite under `docs/community-api/` runnable via Bruno GUI or `@usebruno/cli` headless runner against running services.

---

## 3. Environment & Configuration Standards

### 3.1. Database Isolation
- Test runtime uses in-memory H2 with PostgreSQL compatibility mode:
  ```properties
  spring.datasource.url=jdbc:h2:mem:community_test_db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH
  spring.datasource.driver-class-name=org.h2.Driver
  spring.jpa.hibernate.ddl-auto=create-drop
  spring.flyway.enabled=false
  ```
- Flyway is disabled during in-memory H2 tests to prevent unsupported PostgreSQL native extension commands (e.g. `pgcrypto` or `gen_random_uuid()`), while Hibernate generates compatible schemas dynamically.
- Each test method is annotated with `@Transactional` or performs explicit setup/teardown ensuring test isolation and clean state.

### 3.2. Broker-less Outbox Verification
- RabbitMQ broker dependency is decoupled using Spring's `ObjectProvider<RabbitTemplate>`:
  - If a real RabbitMQ broker is present (e.g. in containerized CI), events are dispatched to the topic exchange `lms.events`.
  - In unit/integration test runs without RabbitMQ, the publisher service gracefully marks pending events as `SENT` without failing.

### 3.3. Feign Inter-Service Client Mocking
- Microservice dependencies (`CourseClient` for course status/ownership, `EnrollmentClient` for active student enrollment) are mocked using Spring Boot `@MockBean` during MockMvc integration tests to simulate:
  - Valid student enrollment (`enrolled: true`, `status: ACTIVE`).
  - Unenrolled student (`enrolled: false`, triggering HTTP 403 `NOT_ENROLLED`).
  - Published course vs. draft/suspended course (`COURSE_NOT_PUBLISHED`).
  - Downstream service outage / circuit breaker open (`COURSE_SERVICE_UNAVAILABLE` or `ENROLLMENT_SERVICE_UNAVAILABLE` HTTP 503).

### 3.4. Gateway Security Header Interception
- All authenticated endpoints simulate API Gateway header propagation:
  - `X-User-Id`: UUID string of the authenticated user.
  - `X-User-Roles`: Role string or comma-separated roles (`ROLE_STUDENT`, `ROLE_INSTRUCTOR`, `ROLE_ADMIN`).
- Tests verify correct extraction, role authorization, and proper RFC 7807 401/403 responses when headers are absent, malformed, or unauthorized.

---

## 4. Test Directory Layout

```
community-service/
├── docs/
│   └── community-api/                           # Tier 5: Bruno OpenCollection Suite
│       ├── opencollection.yml                   # Root collection definition
│       ├── ping.yml                             # Health check probe
│       ├── 01-reviews/                          # Course Reviews API (7 endpoints + negatives)
│       │   ├── folder.yml
│       │   ├── 01-create-review-success.yml
│       │   ├── 02-error-create-review-not-enrolled.yml
│       │   ├── 03-error-create-review-invalid-rating.yml
│       │   ├── 04-error-create-review-already-exists.yml
│       │   ├── 05-get-course-reviews-paginated.yml
│       │   ├── 06-get-review-summary-breakdown.yml
│       │   ├── 07-get-current-user-review-me.yml
│       │   ├── 08-update-current-user-review-me.yml
│       │   ├── 09-delete-current-user-review-me.yml
│       │   └── 10-error-review-missing-user-header.yml
│       ├── 02-qa-threads/                       # Lesson Threaded Q&A (10 endpoints + negatives)
│       │   ├── folder.yml
│       │   ├── 01-create-qa-thread-success.yml
│       │   ├── 02-error-create-qa-thread-blank-title.yml
│       │   ├── 03-error-create-qa-thread-not-enrolled.yml
│       │   ├── 04-get-lesson-qa-threads-paginated.yml
│       │   ├── 05-get-qa-thread-detail-nested-tree.yml
│       │   ├── 06-update-qa-thread-by-author.yml
│       │   ├── 07-error-update-qa-thread-forbidden.yml
│       │   ├── 08-pin-unpin-qa-thread-instructor.yml
│       │   ├── 09-error-pin-qa-thread-student-forbidden.yml
│       │   ├── 10-resolve-unresolve-qa-thread.yml
│       │   ├── 11-delete-qa-thread-author-or-admin.yml
│       │   └── 12-error-qa-thread-not-found.yml
│       ├── 03-qa-answers/                       # Q&A Answers (3 endpoints + negatives)
│       │   ├── folder.yml
│       │   ├── 01-post-root-answer-success.yml
│       │   ├── 02-post-nested-reply-answer-success.yml
│       │   ├── 03-error-post-answer-max-depth-exceeded.yml
│       │   ├── 04-update-answer-by-author.yml
│       │   ├── 05-error-update-answer-not-author.yml
│       │   ├── 06-delete-answer-preserve-tree.yml
│       │   └── 07-error-post-answer-parent-not-found.yml
│       ├── 04-announcements/                   # Course Announcements (5 endpoints + negatives)
│       │   ├── folder.yml
│       │   ├── 01-create-announcement-by-instructor.yml
│       │   ├── 02-error-create-announcement-student-forbidden.yml
│       │   ├── 03-get-course-announcements-paginated.yml
│       │   ├── 04-get-announcement-by-id.yml
│       │   ├── 05-update-announcement-by-instructor.yml
│       │   ├── 06-delete-announcement-by-instructor.yml
│       │   └── 07-error-announcement-not-found.yml
│       └── 05-internal/                         # Internal Microservice APIs
│           ├── folder.yml
│           ├── 01-get-course-rating-breakdown-success.yml
│           └── 02-error-get-course-breakdown-not-found.yml
│
└── src/test/java/vn/edu/lms/community/          # Java Test Source
    ├── CommunityServiceApplicationTests.java    # Spring Context Load Test
    ├── controller/                              # Controller Unit Tests
    ├── repository/                              # JPA Integration Tests
    └── e2e/                                     # Tier 4: Spring MockMvc E2E Integration Suite
        ├── BaseE2ETest.java                     # Base abstract test with common fixtures & helpers
        ├── CourseReviewE2ETest.java             # Reviews E2E (Endpoints #1 - #6, #11)
        ├── LessonQaThreadE2ETest.java           # Q&A Threads E2E (Endpoints #7 - #11, #15, #16)
        ├── QaAnswerE2ETest.java                 # Q&A Answers E2E (Endpoints #12 - #14)
        ├── AnnouncementE2ETest.java             # Announcements E2E (Endpoints #17 - #21)
        └── InternalBreakdownE2ETest.java        # Internal Service APIs E2E (Endpoint #22)
```

---

## 5. Domain Invariant Verification Matrix

| Domain | Invariant / Business Rule | Enforcing Mechanism | Automated Verification |
|:---|:---|:---|:---|
| **Reviews** | Exactly 1 active review per student per course | DB Partial Unique Index `idx_reviews_course_student_unique` + Service check | Test creates second review -> asserts HTTP 409 `ALREADY_REVIEWED` |
| **Reviews** | Rating must be integer 1 to 5 inclusive | Jakarta `@Min(1)`, `@Max(5)` + DB Check constraint | Test submits rating 0 and 6 -> asserts HTTP 400 `INVALID_RATING_VALUE` |
| **Reviews** | Student must be enrolled in course | Feign `EnrollmentClient` active enrollment check | Test with non-enrolled student -> asserts HTTP 403 `NOT_ENROLLED` |
| **Reviews** | Soft delete allows re-reviewing | Partial index filters `WHERE is_deleted = false` | Test deletes review, submits new review -> asserts HTTP 201 Created |
| **Reviews** | Aggregation rounding to 1 decimal place | Math rounding: `ROUND(avg, 1)` | Test submits ratings (5, 4, 5) -> asserts `averageRating: 4.7` |
| **Reviews** | Zero reviews summary safety | Null-safe service calculation | Test empty course -> asserts `averageRating: 0.0`, `totalReviews: 0` |
| **Q&A** | Tied strictly to lesson | Foreign key reference `lesson_id` | Test queries by `lessonId` -> returns only threads for that lesson |
| **Q&A** | Max 2-tier tree (Thread -> Root Answer -> Reply) | Service depth check: `parent.parentId == null` | Test replies to reply -> asserts HTTP 400 `MAX_DEPTH_EXCEEDED` |
| **Q&A** | Soft-delete continuity preservation | Replaces content with `"[Bình luận này đã bị xóa bởi tác giả]"` | Test deletes answer with replies -> content replaced, replies intact |
| **Q&A** | Instructor answer highlighted | Flag `isInstructorAnswer = true` when role is `ROLE_INSTRUCTOR` | Test instructor posts answer -> asserts `isInstructorAnswer: true` |
| **Q&A** | Pinned threads stay on top | Query order: `is_pinned DESC, created_at DESC` | Test pinned thread returned first regardless of date |
| **Q&A** | Author or Admin can edit/delete thread | Gateway Header `X-User-Id` match or `ROLE_ADMIN` | Test other student edits -> asserts HTTP 403 `FORBIDDEN_OPERATION` |
| **Announcements** | Only course instructor or Admin can publish | Ownership check against `CourseClient.instructorId` | Test non-instructor student posts -> asserts HTTP 403 `FORBIDDEN_OPERATION` |
| **Resilience** | Fail-Closed on write operations | Resilience4j Circuit Breaker fallback throwing 503 | Test Course/Enrollment outage on review post -> asserts HTTP 503 |
| **RFC 7807** | Standardized error responses | `GlobalExceptionHandler` creating `ProblemDetail` | Asserts `application/problem+json`, `status`, `title`, `detail`, `instance` |

---

## 6. Execution Commands & Automation

### 6.1. Running Java Test Suites via Maven
```bash
# Run entire test suite (Unit, Repository, and E2E MockMvc)
mvn test

# Run only E2E integration test classes
mvn test -Dtest="vn.edu.lms.community.e2e.*"

# Run a specific domain E2E test class
mvn test -Dtest=CourseReviewE2ETest
mvn test -Dtest=LessonQaThreadE2ETest
mvn test -Dtest=QaAnswerE2ETest
mvn test -Dtest=AnnouncementE2ETest
mvn test -Dtest=InternalBreakdownE2ETest
```

### 6.2. Running Bruno OpenCollection CLI
```bash
# Install Bruno CLI globally (if not installed)
npm install -g @usebruno/cli

# Run complete Bruno test collection against local server (Port 8083)
bru run docs/community-api --env local

# Run individual feature collections
bru run docs/community-api/01-reviews --env local
bru run docs/community-api/02-qa-threads --env local
bru run docs/community-api/03-qa-answers --env local
bru run docs/community-api/04-announcements --env local
bru run docs/community-api/05-internal --env local
```

---

## 7. Quality Gates & Acceptance Thresholds
- **Zero Test Failures:** 100% of automated tests in `src/test/java/vn/edu/lms/community/e2e/` must pass.
- **RFC 7807 Compliance:** All 4xx and 5xx responses must match `application/problem+json` format with valid `type`, `title`, `status`, and `detail`.
- **Stateless Gateway Decoupling:** Every controller endpoint must function purely with Gateway headers without session state.
- **Traceability:** Every test case corresponds directly to an endpoint and business rule defined in `docs/API_AND_EVENTS_CHEATSHEET.md` and `PROJECT.md`.
