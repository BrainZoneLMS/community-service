# ĐẶC TẢ NGỮ CẢNH KỸ THUẬT CHI TIẾT (CONTEXT SPECIFICATION)
## Community & Engagement Service (`DES-SRV-03`) — LMS Microservices Platform

> **Phiên bản tài liệu:** 1.0 (Trích xuất toàn diện từ `@brainstorm`)  
> **Nguồn trích xuất chính:** [DES-SRV-03](../../brainstorm/design/services/DES-SRV-03_Community_Service.md), [DES-001](../../brainstorm/design/DES-001.md), [KABA_MICROSERVICES_HANDBOOK](../../brainstorm/handbook/KABA_MICROSERVICES_HANDBOOK.md), [02_SRS](../../brainstorm/requirements/02_SRS.md), [V1 Flyway Migration](../../brainstorm/database/migrations/community_service/V1__init_community_schema.sql), [ADR-001..009](../../brainstorm/design/adr).  
> **Mục đích:** Đóng gói trọn vẹn ranh giới, nghiệp vụ, lược đồ CSDL, hợp đồng API, sự kiện miền và kiến trúc chịu lỗi cho riêng `community-service`, giúp lập trình viên và AI Agent triển khai mã nguồn độc lập, chính xác tuyệt đối mà không cần tra cứu phân tán.

---

## MỤC LỤC
1. [Tổng quan Ranh giới & Trọng tâm Dịch vụ](#1-tổng-quan-ranh-giới--trọng-tâm-dịch-vụ)
2. [Ma trận Use Cases & Luồng Nghiệp vụ Chính](#2-ma-trận-use-cases--luồng-nghiệp-vụ-chính)
3. [Quy tắc Nghiệp vụ & Bất biến Miền (Business Invariants)](#3-quy-tắc-nghiệp-vụ--bất-biến-miền-business-invariants)
4. [Thiết kế Cơ sở Dữ liệu & Flyway Schema (community_db)](#4-thiết-kế-cơ-sở-dữ-liệu--flyway-schema-community_db)
5. [Hợp đồng RESTful API (Public & Internal APIs)](#5-hợp-đồng-restful-api-public--internal-apis)
6. [Giao tiếp Liên Dịch vụ (OpenFeign & RabbitMQ Domain Events)](#6-giao-tiếp-liên-dịch-vụ-openfeign--rabbitmq-domain-events)
7. [Bảo mật, Caching Redis, Hiệu năng & RFC 7807](#7-bảo-mật-caching-redis-hiệu-năng--rfc-7807)
8. [Khoảng cách Hiện trạng (Gap Analysis) & Kế hoạch Lập trình Chi tiết](#8-khoảng-cách-hiện-trạng-gap-analysis--kế-hoạch-lập-trình-chi-tiết)

---

## 1. Tổng quan Ranh giới & Trọng tâm Dịch vụ

### 1.1. Phạm vi & Trách nhiệm Cốt lõi (Single Source of Truth)
**Community & Engagement Service** (`DES-SRV-03`) là dịch vụ vệ tinh (Satellite Service) quản lý toàn bộ các tương tác xã hội và phản hồi chất lượng đào tạo giữa Học viên và Giảng viên trong hệ sinh thái LMS:
1. **Đánh giá & Chấm điểm Khóa học (Reviews & Ratings):**
   * Quản lý vòng đời bản ghi đánh giá (`reviews`), tiếp nhận số sao từ `1..5` kèm nhận xét.
   * Thực thi bất biến: **Duy nhất 1 đánh giá hoạt động** cho mỗi cặp `(course_id, student_id)`.
   * Tính toán thuật toán tổng hợp điểm trung bình (**Rating Aggregation**) và phân bổ phổ sao (`breakdown`).
2. **Diễn đàn Hỏi đáp & Thảo luận theo Bài học (Threaded Lesson Q&A):**
   * Quản lý các chủ đề hỏi đáp (`qa_threads`) gắn liền theo từng bài giảng (`lesson_id`).
   * Hỗ trợ mốc thời gian video (`video_timestamp_seconds`) để tua trực tiếp đến phân đoạn cần hỏi.
   * Quản lý cây câu trả lời và phản hồi phân cấp lồng nhau (`qa_answers`).
   * Quản lý quyền điều phối của Giảng viên: **Ghim (`is_pinned`)** câu hỏi lên đầu và **Đánh dấu giải quyết (`is_resolved`)**.
3. **Kênh Bản tin Thông báo Khóa học (Course Announcements):**
   * Quản lý bản tin thông báo (`announcements`) do Giảng viên phát đi cho toàn bộ học viên ghi danh.
4. **Phát hành Sự kiện Miền (Domain Events Publisher):**
   * Xuất bản 4 sự kiện qua Transactional Outbox Pattern lên Topic Exchange `lms.events`: `COURSE_REVIEWED`, `QA_QUESTION_POSTED`, `QA_ANSWER_POSTED`, `ANNOUNCEMENT_POSTED`.
5. **Cung cấp Dữ liệu Thống kê Đánh giá Nội bộ:**
   * Endpoint nội bộ `GET /internal/reviews/courses/{courseId}/breakdown` phục vụ BFF Gateway tổng hợp Instructor Course Analytics.

### 1.2. Ranh giới Loại trừ (Out-of-Scope)
* **Không lưu thông tin khóa học / bài giảng:** Dữ liệu khóa học, trạng thái phát hành, cấu trúc chương mục, video URL thuộc thẩm quyền của **Course & Content Service** (`DES-SRV-02`).
* **Không quản lý ghi danh & tiến độ:** Việc xác nhận học viên đã ghi danh hợp lệ (`ACTIVE`) thuộc thẩm quyền duy nhất của **Enrollment & Progress Service** (`DES-SRV-04`). Community Service chỉ gọi OpenFeign để thẩm định quyền.
* **Không gửi Email hoặc lưu trữ thông báo cá nhân:** Việc quạt thông báo in-app và gửi email giao dịch do **Notification Service** (`DES-SRV-06`) đảm nhiệm sau khi tiêu thụ RabbitMQ events.
* **Không lưu trữ nhị phân dung lượng lớn:** File đính kèm/ảnh đại diện lưu trên MinIO S3 bucket `lms-public-assets`, Community Service chỉ lưu đường dẫn URL.

### 1.3. Thông số Kỹ thuật & Cổng Dịch vụ
* **Nền tảng:** Java 21 LTS, Spring Boot 3.3.4 (hoặc 4.x), Spring Data JPA, Hibernate 6.x.
* **Luồng ảo (ADR-007):** Bật `spring.threads.virtual.enabled=true` (Project Loom).
* **Cơ sở dữ liệu:** PostgreSQL 16, CSDL `community_db`, quản lý bởi Flyway.
* **Bộ nhớ đệm:** Redis 7.x (Cache-Aside + Distributed Lock).
* **Cổng dịch vụ:**
  * Nội bộ Docker Container: `8085/tcp` (kết nối mạng `lms-app-net`).
  * Môi trường Local Dev / Standalone: `8083` (khai báo trong `application.yml`).
* **Mạng Docker 3-tier Zero-Trust (ADR-008):**
  * `lms-app-net`: Nhận request từ API Gateway, gọi OpenFeign sang các service khác, kết nối Redis và RabbitMQ.
  * `lms-data-net`: Kết nối riêng biệt tới PostgreSQL `postgres_community:5432`.
  * Tuyệt đối không mở port CSDL hoặc port service trực tiếp ra Internet.

---

## 2. Ma trận Use Cases & Luồng Nghiệp vụ Chính

### 2.1. Danh mục Use Cases Bao phủ

| Mã Use Case | Tên Use Case | Vai trò | Trách nhiệm của Community Service |
| :--- | :--- | :--- | :--- |
| **`UC-STU-06`** | Đánh giá & Nhận xét khóa học | `ROLE_STUDENT` | Kiểm tra điều kiện (Course PUBLISHED, Enrollment ACTIVE), lưu review, tính toán rating avg, xuất bản `COURSE_REVIEWED`. |
| **`UC-STU-05`** | Hỏi đáp & Thảo luận dưới bài học | `ROLE_STUDENT` | Kiểm tra ghi danh, lưu chủ đề Q&A với `video_timestamp_seconds`, quản lý phản hồi lồng nhau, xuất bản sự kiện Q&A. |
| **`UC-INS-08`** | Điều phối thảo luận Q&A học viên | `ROLE_INSTRUCTOR` | Xác thực giảng viên sở hữu khóa học, Ghim/Bỏ ghim (`is_pinned`), đánh dấu câu hỏi Đã giải quyết (`is_resolved`). |
| **`UC-INS-09`** | Đăng bản tin thông báo khóa học | `ROLE_INSTRUCTOR` | Xác thực giảng viên, lưu bản tin thông báo, xuất bản sự kiện `ANNOUNCEMENT_POSTED`. |
| **`UC-INS-10`** | Xem Dashboard thống kê & Báo cáo | `ROLE_INSTRUCTOR` | **Collaborator:** Cung cấp endpoint nội bộ `GET /internal/reviews/courses/{courseId}/breakdown`. |
| **`UC-GUEST-02`** | Xem chi tiết & Học thử bài giảng | `GUEST` / `STUDENT` | **Collaborator:** Cung cấp API công khai xem danh sách review (`/reviews`) và tóm tắt điểm sao (`/reviews/summary`). |

---

### 2.2. Sơ đồ Tuần tự Nghiệp vụ Trọng yếu

#### Luồng 1: Học viên Đánh giá Khóa học & Lan tỏa Rating Aggregation (`UC-STU-06`)
```mermaid
sequenceDiagram
    autonumber
    actor Stu as Học viên (Student)
    participant GW as API Gateway
    participant COMM as Community Service
    participant CRS as Course Service
    participant ENR as Enrollment Service
    participant DB as PostgreSQL (community_db)
    participant MQ as RabbitMQ (lms.events)
    participant NOTIF as Notification Service

    Stu->>GW: POST /api/v1/courses/{courseId}/reviews (rating: 5, comment: "...")
    GW->>GW: Xác thực JWT, inject X-User-Id, X-User-Roles
    GW->>COMM: Forward Request kèm Headers

    COMM->>CRS: GET /internal/courses/{courseId}/status (OpenFeign + Circuit Breaker)
    alt Khóa học không PUBLISHED
        COMM-->>GW: 403 Forbidden (COURSE_NOT_PUBLISHED)
        GW-->>Stu: 403 Forbidden
    end

    COMM->>ENR: GET /internal/enrollments/check?studentId={studentId}&courseId={courseId}
    alt Chưa ghi danh hoặc trạng thái != ACTIVE
        COMM-->>GW: 403 Forbidden (NOT_ENROLLED)
        GW-->>Stu: 403 Forbidden
    end

    COMM->>DB: Kiểm tra bản ghi reviews hiện tại của studentId trong courseId
    alt Đã tồn tại đánh giá (is_deleted = false)
        COMM-->>GW: 409 Conflict (ALREADY_REVIEWED)
        GW-->>Stu: 409 Conflict
    else Hợp lệ
        rect rgb(240, 248, 255)
            Note over COMM,DB: Giao dịch CSDL Cục bộ (Local DB Transaction)
            COMM->>DB: INSERT INTO reviews (course_id, student_id, rating, comment, ...)
            COMM->>DB: INSERT INTO outbox_events (COURSE_REVIEWED, payload ECST)
        end
        DB-->>COMM: Commit thành công

        Note over COMM: Rating Aggregation & Xóa Cache Redis: cache:community:ratings:{courseId}
        COMM-->>GW: 201 Created (ReviewResponseDTO)
        GW-->>Stu: 201 Created

        Note over COMM,MQ: Outbox Poller quét và đẩy sự kiện lên RabbitMQ
        COMM->>MQ: Publish COURSE_REVIEWED (routing key: community.review.posted)
        par Cập nhật Read-model tại Course Service
            MQ->>CRS: Consume -> Cập nhật courses.rating_avg & rating_count
        and Gửi thông báo cho Giảng viên
            MQ->>NOTIF: Consume -> Tạo in-app thông báo cho instructor
        end
    end
```

#### Luồng 2: Hỏi đáp & Thảo luận Lồng nhau dưới Bài học (`UC-STU-05`)
```mermaid
sequenceDiagram
    autonumber
    actor Stu as Học viên
    participant GW as API Gateway
    participant COMM as Community Service
    participant ENR as Enrollment Service
    participant DB as PostgreSQL (community_db)
    participant MQ as RabbitMQ (lms.events)

    Stu->>GW: POST /api/v1/lessons/{lessonId}/qa/threads (title, content, videoTimestampSeconds)
    GW->>COMM: Forward (X-User-Id, ROLE_STUDENT)
    COMM->>ENR: GET /internal/enrollments/check?studentId={}&courseId={}
    ENR-->>COMM: 200 OK (isEnrolled: true)

    rect rgb(240, 248, 255)
        COMM->>DB: INSERT INTO qa_threads (lesson_id, student_id, title, content, timestamp, ...)
        COMM->>DB: INSERT INTO outbox_events (QA_QUESTION_POSTED)
    end
    DB-->>COMM: Commit OK
    COMM-->>GW: 201 Created (QaThreadResponseDTO)

    COMM->>MQ: Publish QA_QUESTION_POSTED (community.qa.question_posted)
```

---

## 3. Quy tắc Nghiệp vụ & Bất biến Miền (Business Invariants)

* **`BR-COMM-01` — Điều kiện Đánh giá & Bất biến 1 Đánh giá Duy nhất:**
  * Học viên chỉ được đánh giá khi khóa học đang `PUBLISHED` và ghi danh đang `ACTIVE`.
  * Mỗi học viên chỉ có **tối đa 1 bản ghi đánh giá hoạt động (`is_deleted = false`)** cho mỗi khóa học. Khi muốn đổi số sao hoặc nhận xét, bắt buộc gọi API cập nhật (`PUT /api/v1/courses/{courseId}/reviews/me`).
* **`BR-COMM-02` — Thang điểm Sao Chuẩn & Quy cách Nhận xét:**
  * Điểm số sao (`rating`) bắt buộc là số nguyên $\in \{1, 2, 3, 4, 5\}$. Giá trị khác lập tức bị từ chối với mã lỗi `400 Bad Request` (`INVALID_RATING_VALUE`).
  * Nhận xét (`comment`) là tùy chọn; nếu có, độ dài tối đa 2000 ký tự.
* **`BR-COMM-03` — Thuật toán Tổng hợp Điểm Đánh giá Sao (Rating Aggregation):**
  $$\text{rating\_avg} = \operatorname{ROUND}\left(\frac{\sum_{i=1}^N \text{rating}_i}{N}, 1\right)$$
  * Làm tròn số học đến 1 chữ số thập phân. Nếu $N = 0 \rightarrow \text{rating\_avg} = 0.0$.
  * Lưu cache Redis `cache:community:ratings:{courseId}` với TTL 15 phút. Xóa cache ngay khi có review mới, sửa hoặc xóa.
  * Xuất bản sự kiện `COURSE_REVIEWED` để `course-service` đồng bộ cột đọc nhanh `courses.rating_avg` và `courses.rating_count`.
* **`BR-COMM-04` — Điều kiện Hỏi đáp Q&A & Video Timestamp:**
  * Học viên phải ghi danh khóa học để đặt câu hỏi hoặc gửi phản hồi.
  * Tiêu đề câu hỏi: 10–255 ký tự. Nội dung câu hỏi: tối thiểu 10 ký tự.
  * Mốc thời gian `video_timestamp_seconds`: Số nguyên $\ge 0$ (tính bằng giây).
* **`BR-COMM-05` — Cấu trúc Thảo luận Lồng nhau & Xóa mềm Bảo toàn:**
  * Cây thảo luận tối đa 2 tầng: Thread $\rightarrow$ Answers (`parent_id = NULL`) $\rightarrow$ Replies (`parent_id = answerId`).
  * Khi tác giả xóa phản hồi (`DELETE /api/v1/qa/answers/{id}`):
    * Nếu bản ghi **có phản hồi con**: Đánh dấu `is_deleted = true`, nội dung hiển thị thay thế bằng chuỗi `"[Bình luận này đã bị xóa bởi tác giả]"` để giữ nguyên mạch thảo luận.
    * Nếu bản ghi **không có phản hồi con**: Ẩn hoàn toàn khỏi danh sách trả về.
* **`BR-COMM-06` — Quyền Điều phối của Giảng viên (Ghim & Resolved):**
  * Ghim câu hỏi (`is_pinned`): Chỉ Giảng viên sở hữu khóa học (`instructor_id == course.instructor_id`) hoặc Admin mới có quyền ghim. Câu hỏi được ghim luôn nằm trên cùng.
  * Đánh dấu Đã giải quyết (`is_resolved`): Giảng viên sở hữu khóa học HOẶC chính tác giả câu hỏi có quyền đánh dấu.
* **`BR-COMM-07` — Bản tin Thông báo Khóa học:**
  * Chỉ Giảng viên phụ trách khóa học hoặc Admin mới được phép đăng, sửa, xóa bản tin.
  * Khóa học phải ở trạng thái `PUBLISHED`. Khi đăng thành công, xuất bản sự kiện `ANNOUNCEMENT_POSTED`. Khi sửa bản tin, chỉ cập nhật nội dung và gắn nhãn "Đã chỉnh sửa", tuyệt đối không gửi lại thông báo trùng lặp.
* **Xử lý Tình huống Biên (Edge Cases):**
  * Khóa học bị `SUSPENDED`: Khóa toàn bộ tính năng ghi mới (tạo review, Q&A, bản tin), chỉ cho phép đọc dữ liệu cũ.
  * Chống click đúp (Double Submit): Client gửi `X-Idempotency-Key`, Community Service chiếm Redis Distributed Lock trong 10 giây; nếu phát hiện trùng lặp trả về `409 Conflict`.
  * Hủy ghi danh: Giữ lại review lịch sử; chặn đặt câu hỏi Q&A mới.

---

## 4. Thiết kế Cơ sở Dữ liệu & Flyway Schema (`community_db`)

### 4.1. Sơ đồ Thực thể Quan hệ (ERD)
```mermaid
erDiagram
    REVIEWS {
        uuid id PK
        uuid course_id "Logical FK -> course_db"
        uuid student_id "Logical FK -> auth_db"
        smallint rating "CHECK 1..5"
        text comment "Max 2000 chars"
        boolean is_edited "Default false"
        boolean is_deleted "Default false"
        timestamptz deleted_at
        timestamptz created_at
        timestamptz updated_at
    }

    QA_THREADS ||--o{ QA_ANSWERS : "contains"
    QA_ANSWERS ||--o{ QA_ANSWERS : "replies to (parent_id)"

    QA_THREADS {
        uuid id PK
        uuid course_id "Logical FK"
        uuid lesson_id "Logical FK -> course_db"
        uuid student_id "Logical FK -> auth_db"
        varchar title "10..255 chars"
        text content "Min 10 chars"
        int video_timestamp_seconds ">= 0"
        boolean is_pinned "Default false"
        timestamptz pinned_at
        boolean is_resolved "Default false"
        timestamptz resolved_at
        uuid resolved_by
        int answers_count "Denormalized Counter"
        boolean is_edited "Default false"
        boolean is_deleted "Default false"
        timestamptz deleted_at
        timestamptz created_at
        timestamptz updated_at
    }

    QA_ANSWERS {
        uuid id PK
        uuid thread_id FK "REFERENCES qa_threads(id)"
        uuid parent_id FK "REFERENCES qa_answers(id)"
        uuid author_id "Logical FK"
        varchar author_role "ROLE_STUDENT | ROLE_INSTRUCTOR"
        boolean is_instructor_answer "Default false"
        text content
        boolean is_edited "Default false"
        boolean is_deleted "Default false"
        timestamptz deleted_at
        timestamptz created_at
        timestamptz updated_at
    }

    ANNOUNCEMENTS {
        uuid id PK
        uuid course_id "Logical FK"
        uuid instructor_id "Logical FK"
        varchar title "5..255 chars"
        text content
        boolean is_edited "Default false"
        boolean is_deleted "Default false"
        timestamptz deleted_at
        timestamptz created_at
        timestamptz updated_at
    }

    OUTBOX_EVENTS {
        uuid id PK
        varchar aggregate_type "Review | QaThread | QaAnswer | Announcement"
        uuid aggregate_id
        varchar event_type "COURSE_REVIEWED | QA_... | ANNOUNCEMENT_..."
        jsonb payload "Envelope chuẩn 7 trường"
        varchar status "PENDING | PROCESSING | SENT | FAILED"
        timestamptz created_at
        timestamptz processed_at
    }
```

### 4.2. Danh mục Chỉ mục Tối ưu (Indexes)
1. **Ràng buộc duy nhất Đánh giá (Unique Partial Index):**
   ```sql
   CREATE UNIQUE INDEX idx_reviews_course_student_unique 
   ON reviews (course_id, student_id) 
   WHERE is_deleted = false;
   ```
2. **Chỉ mục tổng hợp Điểm sao (Rating Aggregation Index):**
   ```sql
   CREATE INDEX idx_reviews_course_rating 
   ON reviews (course_id, rating) 
   WHERE is_deleted = false;
   ```
3. **Chỉ mục phân trang Đánh giá mới nhất:**
   ```sql
   CREATE INDEX idx_reviews_course_created 
   ON reviews (course_id, created_at DESC) 
   WHERE is_deleted = false;
   ```
4. **Chỉ mục danh sách Thảo luận theo Bài học (Pinned First):**
   ```sql
   CREATE INDEX idx_qa_threads_lesson_pinned 
   ON qa_threads (lesson_id, is_pinned DESC, created_at DESC) 
   WHERE is_deleted = false;
   ```
5. **Chỉ mục cây Thảo luận lồng nhau:**
   ```sql
   CREATE INDEX idx_qa_answers_thread_created 
   ON qa_answers (thread_id, created_at ASC) 
   WHERE is_deleted = false;

   CREATE INDEX idx_qa_answers_parent 
   ON qa_answers (parent_id) 
   WHERE is_deleted = false AND parent_id IS NOT NULL;
   ```
6. **Chỉ mục quét Outbox Events chưa xử lý:**
   ```sql
   CREATE INDEX idx_outbox_events_pending 
   ON outbox_events (created_at ASC) 
   WHERE status = 'PENDING';
   ```

---

## 5. Hợp đồng RESTful API (Public & Internal APIs)

### 5.1. Danh mục Public Endpoints (`/api/v1/...`)

| Method | Endpoint URI | RBAC | Chức năng chính | Use Case |
| :--- | :--- | :--- | :--- | :--- |
| **`POST`** | `/api/v1/courses/{courseId}/reviews` | `ROLE_STUDENT` | Gửi đánh giá sao (1..5) và nhận xét mới | `UC-STU-06` |
| **`GET`** | `/api/v1/courses/{courseId}/reviews` | Public | Xem danh sách đánh giá (phân trang, lọc `rating`) | `UC-STU-06`, `UC-GUEST-02` |
| **`GET`** | `/api/v1/courses/{courseId}/reviews/summary` | Public | Lấy điểm trung bình và phân bổ sao (Breakdown) | `UC-STU-06`, `UC-GUEST-02` |
| **`GET`** | `/api/v1/courses/{courseId}/reviews/me` | `ROLE_STUDENT` | Lấy đánh giá của chính học viên đang đăng nhập | `UC-STU-06` |
| **`PUT`** | `/api/v1/courses/{courseId}/reviews/me` | `ROLE_STUDENT` | Sửa số sao hoặc nhận xét của chính mình | `UC-STU-06` |
| **`DELETE`**| `/api/v1/courses/{courseId}/reviews/me` | `ROLE_STUDENT` | Xóa mềm đánh giá của chính mình | `UC-STU-06` |
| **`POST`** | `/api/v1/lessons/{lessonId}/qa/threads` | `ROLE_STUDENT` | Đặt câu hỏi thảo luận mới dưới bài học | `UC-STU-05` |
| **`GET`** | `/api/v1/lessons/{lessonId}/qa/threads` | Public/Student | Lấy danh sách câu hỏi theo bài học (ưu tiên Pinned) | `UC-STU-05` |
| **`GET`** | `/api/v1/qa/threads/{threadId}` | Public/Student | Xem chi tiết câu hỏi và toàn bộ cây câu trả lời | `UC-STU-05` |
| **`PUT`** | `/api/v1/qa/threads/{threadId}` | Tác giả câu hỏi | Chỉnh sửa tiêu đề / nội dung câu hỏi | `UC-STU-05` |
| **`DELETE`**| `/api/v1/qa/threads/{threadId}` | Tác giả / Admin | Xóa mềm câu hỏi | `UC-STU-05` |
| **`POST`** | `/api/v1/qa/threads/{threadId}/answers` | Student / Ins | Trả lời câu hỏi hoặc phản hồi lồng nhau (`parentId`) | `UC-STU-05` |
| **`PUT`** | `/api/v1/qa/answers/{answerId}` | Tác giả answer | Chỉnh sửa nội dung câu trả lời | `UC-STU-05` |
| **`DELETE`**| `/api/v1/qa/answers/{answerId}` | Tác giả / Admin | Xóa mềm câu trả lời (bảo toàn nếu có reply con) | `UC-STU-05` |
| **`PATCH`**| `/api/v1/instructor/qa/threads/{threadId}/pin` | `ROLE_INSTRUCTOR` | Giảng viên ghim / bỏ ghim câu hỏi | `UC-INS-08` |
| **`PATCH`**| `/api/v1/qa/threads/{threadId}/resolve` | Student / Ins | Đánh dấu câu hỏi đã giải quyết hoặc mở lại | `UC-INS-08` |
| **`POST`** | `/api/v1/instructor/courses/{courseId}/announcements` | `ROLE_INSTRUCTOR` | Giảng viên phát bản tin thông báo mới | `UC-INS-09` |
| **`GET`** | `/api/v1/courses/{courseId}/announcements` | Public/Student | Xem danh sách bản tin thông báo của khóa học | `UC-INS-09` |
| **`GET`** | `/api/v1/courses/{courseId}/announcements/{id}` | Public/Student | Xem chi tiết bản tin thông báo | `UC-INS-09` |
| **`PUT`** | `/api/v1/instructor/courses/{courseId}/announcements/{id}` | `ROLE_INSTRUCTOR` | Chỉnh sửa nội dung bản tin thông báo | `UC-INS-09` |
| **`DELETE`**| `/api/v1/instructor/courses/{courseId}/announcements/{id}` | `ROLE_INSTRUCTOR` | Xóa mềm bản tin thông báo | `UC-INS-09` |

### 5.2. Danh mục Internal Feign Endpoints (`/internal/...`)

| Method | Endpoint URI | Bên gọi | Chức năng & Dữ liệu cung cấp |
| :--- | :--- | :--- | :--- |
| **`GET`** | `/internal/reviews/courses/{courseId}/breakdown` | Gateway BFF / Course | Trả về tổng review, điểm sao trung bình, phân bổ 1..5 sao và danh sách đánh giá gần nhất phục vụ `UC-INS-10`. |

### 5.3. Định dạng Request / Response Mẫu

#### Tạo Đánh giá: `POST /api/v1/courses/{courseId}/reviews`
* **Request:**
  ```json
  {
    "rating": 5,
    "comment": "Khóa học rất chi tiết và dễ hiểu, thực hành kiến trúc Microservices rất thực tế!"
  }
  ```
* **Response (HTTP 201 Created):**
  ```json
  {
    "success": true,
    "data": {
      "id": "7b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb01",
      "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
      "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "rating": 5,
      "comment": "Khóa học rất chi tiết và dễ hiểu, thực hành kiến trúc Microservices rất thực tế!",
      "isEdited": false,
      "createdAt": "2026-09-18T08:30:00Z"
    }
  }
  ```

#### Tóm tắt Điểm sao: `GET /api/v1/courses/{courseId}/reviews/summary`
* **Response (HTTP 200 OK):**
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

#### Đặt Câu hỏi Q&A: `POST /api/v1/lessons/{lessonId}/qa/threads`
* **Request:**
  ```json
  {
    "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
    "title": "Lỗi kết nối RabbitMQ khi chạy Docker Compose",
    "content": "Thầy cho em hỏi tại sao container báo lỗi connection refused ở port 5672 khi em cấu hình localhost ạ?",
    "videoTimestampSeconds": 165
  }
  ```
* **Response (HTTP 201 Created):**
  ```json
  {
    "success": true,
    "data": {
      "id": "8a1deb4d-3b7d-4bad-9bdd-2b0d7b3dca10",
      "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
      "lessonId": "7e1a2b3c-4d5e-6f7a-8b9c-0d1e2f3a4b5d",
      "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "title": "Lỗi kết nối RabbitMQ khi chạy Docker Compose",
      "content": "Thầy cho em hỏi tại sao container báo lỗi connection refused ở port 5672 khi em cấu hình localhost ạ?",
      "videoTimestampSeconds": 165,
      "isPinned": false,
      "isResolved": false,
      "answersCount": 0,
      "createdAt": "2026-09-18T08:45:00Z"
    }
  }
  ```

### 5.4. Từ điển Mã Lỗi Chuẩn RFC 7807 (`application/problem+json`)

| Mã Ngoại lệ / Enum | HTTP Status | URI Type (`https://api.lms.com/errors/community/...`) | Ngữ cảnh Kích hoạt |
| :--- | :---: | :--- | :--- |
| `NOT_ENROLLED` | 403 | `.../not-enrolled` | Học viên chưa ghi danh hoặc ghi danh không ở trạng thái ACTIVE. |
| `COURSE_NOT_PUBLISHED`| 403 | `.../course-not-published` | Khóa học chưa phát hành (DRAFT, PENDING_REVIEW, SUSPENDED). |
| `ALREADY_REVIEWED` | 409 | `.../already-reviewed` | Học viên đã gửi đánh giá trước đó (vi phạm bất biến 1 review). |
| `INVALID_RATING_VALUE`| 400 | `.../invalid-rating` | Số sao không nằm trong khoảng 1..5. |
| `FORBIDDEN_OPERATION` | 403 | `.../forbidden` | Thao tác không đúng quyền sở hữu hoặc không phải giảng viên khóa học. |
| `RESOURCE_NOT_FOUND` | 404 | `.../not-found` | Không tìm thấy đánh giá, câu hỏi Q&A hoặc thông báo theo ID. |
| `COURSE_SERVICE_UNAVAILABLE`| 503 | `.../course-service-unavailable` | Feign call sang Course Service bị lỗi hoặc Circuit Breaker mở. |
| `ENROLLMENT_SERVICE_UNAVAILABLE`| 503 | `.../enrollment-service-unavailable`| Feign call sang Enrollment Service bị lỗi hoặc Circuit Breaker mở. |

---

## 6. Giao tiếp Liên Dịch vụ (OpenFeign & RabbitMQ Domain Events)

### 6.1. Lời gọi Đồng bộ Ra Ngoài (Outbound OpenFeign)
Tuân thủ nghiêm ngặt mô hình Circuit Breaker Resilience4j ([ADR-003](../../brainstorm/design/adr/ADR-003.md)):

```java
// 1. Kiểm tra trạng thái Khóa học
@FeignClient(name = "course-service", url = "${app.services.course-url}")
public interface CourseClient {
    @GetMapping("/internal/courses/{courseId}/status")
    CourseInternalResponse getCourseStatus(@PathVariable("courseId") UUID courseId);
}

// 2. Kiểm tra quyền Ghi danh của Học viên
@FeignClient(name = "enrollment-service", url = "${app.services.enrollment-url}")
public interface EnrollmentClient {
    @GetMapping("/internal/enrollments/check")
    EnrollmentCheckResponse checkEnrollment(
        @RequestParam("studentId") UUID studentId,
        @RequestParam("courseId") UUID courseId
    );
}
```

* **Chính sách Fail-Closed:** Khi Circuit Breaker mở hoặc timeout (Connect 1s, Read 2s), hệ thống trả về HTTP 503 Service Unavailable, kiên quyết từ chối tạo bản ghi mới để bảo toàn tính toàn vẹn dữ liệu.

### 6.2. Danh mục Sự kiện Miền Phát hành (Published Domain Events)

Tất cả các sự kiện xuất bản lên RabbitMQ Topic Exchange `lms.events` đều tuân thủ **Transactional Outbox Pattern** ([ADR-002](../../brainstorm/design/adr/ADR-002.md)) và **Message Envelope 7 trường chuẩn** ([ADR-001](../../brainstorm/design/adr/ADR-001.md)):

| Tên Sự Kiện | Routing Key | Khi nào phát ra? | Consumer tiếp nhận |
| :--- | :--- | :--- | :--- |
| **`COURSE_REVIEWED`** | `community.review.posted` | Học viên tạo mới, sửa hoặc xóa đánh giá | `course-service` (cập nhật `rating_avg`), `notification-service` |
| **`QA_QUESTION_POSTED`** | `community.qa.question_posted` | Học viên đặt câu hỏi thảo luận mới | `notification-service` (báo giảng viên) |
| **`QA_ANSWER_POSTED`** | `community.qa.answer_posted` | Có phản hồi vào chủ đề thảo luận | `notification-service` (báo tác giả câu hỏi) |
| **`ANNOUNCEMENT_POSTED`**| `community.announcement.posted` | Giảng viên phát bản tin thông báo mới | `notification-service` (quạt in-app & email) |

#### Cấu trúc Payload chuẩn cho `COURSE_REVIEWED`:
```json
{
  "eventId": "e1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
  "eventType": "COURSE_REVIEWED",
  "occurredAt": "2026-09-18T08:30:00Z",
  "producer": "community-service",
  "version": "1.0",
  "correlationId": "c9d8e7f6-a5b4-3c2d-1e0f-9a8b7c6d5e4f",
  "payload": {
    "reviewId": "7b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb01",
    "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
    "courseTitle": "Lập trình Microservices toàn diện",
    "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
    "instructorId": "999e4567-e89b-12d3-a456-426614174000",
    "rating": 5,
    "commentSnippet": "Khóa học rất chi tiết...",
    "action": "CREATED"
  }
}
```

---

## 7. Bảo mật, Caching Redis, Hiệu năng & RFC 7807

### 7.1. Cơ chế Xác thực & Phân quyền Gateway
* Dịch vụ hoàn toàn **Stateless**, không kết nối tới `auth_db`.
* API Gateway xác thực JWT và inject các headers:
  * `X-User-Id: <UUID>`: Định danh người dùng.
  * `X-User-Roles: ROLE_STUDENT | ROLE_INSTRUCTOR | ROLE_ADMIN`: Quyền hạn người dùng.
* Controller đọc trực tiếp `@RequestHeader("X-User-Id") UUID userId` và `@RequestHeader("X-User-Roles") String roles`.

### 7.2. Chiến lược Bộ nhớ đệm Redis (Cache-Aside)
* `cache:community:ratings:{courseId}`: Lưu DTO tổng hợp điểm sao (TTL 15 phút). Xóa cache khi có review tạo mới, sửa hoặc xóa.
* `cache:community:qa:pinned:{lessonId}`: Lưu danh sách câu hỏi ghim (TTL 10 phút). Xóa cache khi Giảng viên ghim hoặc bỏ ghim câu hỏi.
* `lock:community:review:{courseId}:{studentId}`: Distributed lock chống click đúp (TTL 10 giây).

### 7.3. Cấu hình Luồng Ảo Java 21 & HikariCP
Trong `application.yml`:
```yaml
spring:
  threads:
    virtual:
      enabled: true
  datasource:
    hikari:
      maximum-pool-size: 20
      minimum-idle: 10
      idle-timeout: 300000
      connection-timeout: 30000
```

---

## 8. Khoảng cách Hiện trạng (Gap Analysis) & Kế hoạch Lập trình Chi tiết

### 8.1. Bảng Đối soát Mã Nguồn Hiện Tại

| Thành phần | Đã có trong `community-service` | Còn thiếu cần lập trình |
| :--- | :--- | :--- |
| **Entities** | `CourseReview`, `LessonQuestion`, `QaAnswer`, `Announcement`, `OutboxEvent`, `ConsumedEvent` | Cần cập nhật trường `is_edited`, `deleted_at`, `video_timestamp_seconds`, quan hệ `@ManyToOne` / `@OneToMany` chuẩn xác. |
| **Clients** | `CourseClient` (thiếu DTO trạng thái chi tiết) | Cần bổ sung `EnrollmentClient` (`GET /internal/enrollments/check`). Bổ sung Resilience4j Circuit Breaker. |
| **Repositories** | `CourseReviewRepository`, `LessonQuestionRepository` | Cần bổ sung: `QaAnswerRepository`, `AnnouncementRepository`, `OutboxEventRepository`. Viết query tính `AVG(rating)`, `COUNT(*) GROUP BY rating`. |
| **DTOs** | `CourseInternalResponse` | Cần bổ sung toàn bộ Request/Response DTOs cho Reviews, QA, Announcements, Breakdown. |
| **Services** | Chưa có | Cần xây dựng: `CourseReviewService`, `QaThreadService`, `AnnouncementService`, `OutboxService`. |
| **Controllers** | `PingController` | Cần xây dựng: `CourseReviewController`, `QaThreadController`, `AnnouncementController`, `InternalReviewController`. |
| **Outbox Poller** | Chưa có | Cần xây dựng Scheduled Task quét bản ghi `PENDING` và xuất bản RabbitMQ. |
| **Exceptions** | `GlobalExceptionHandler` cơ bản | Cần bổ sung đầy đủ 8 mã lỗi RFC 7807 Problem Details. |

### 8.2. Danh mục Task Triển khai Kế tiếp (Implementation Checklist)
- [ ] **Task 1: CSDL & Entities Alignment** — Rà soát và hoàn thiện 5 Entity JPA khớp 100% với Flyway V1 DDL.
- [ ] **Task 2: Feign Clients & Resilience4j** — Bổ sung `EnrollmentClient`, cấu hình Circuit Breaker Fallback cho cả 2 client.
- [ ] **Task 3: Repositories & Rating Aggregation Queries** — Hoàn thiện các Repository và Spring Data JPA queries.
- [ ] **Task 4: DTOs & Validation Layer** — Tạo các DTOs chuẩn với Jakarta Validation (`@Min(1)`, `@Max(5)`, `@Size`).
- [ ] **Task 5: Service Layer Business Logic** — Hiện thực hóa logic nghiệp vụ, tính điểm trung bình, kiểm tra quyền sở hữu, lưu Outbox.
- [ ] **Task 6: REST Controllers & RFC 7807 Exception Advice** — Hoàn thiện toàn bộ endpoints Public và Internal.
- [ ] **Task 7: Redis Cache-Aside & Outbox Poller** — Tích hợp cache Redis và Outbox Scheduled Publisher.
- [ ] **Task 8: Unit & Integration Testing** — Viết trọn bộ Unit Tests và MockMvc Tests bao phủ 4 Use Cases chính (`UC-STU-05`, `UC-STU-06`, `UC-INS-08`, `UC-INS-09`).
