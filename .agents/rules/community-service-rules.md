---
trigger: always_on
---

# Quy Tắc Cục Bộ & Ngữ Cảnh Dịch Vụ Community Service (Community Service Rules)

## 1. Thông Tin Dịch Vụ & Trách Nhiệm Cốt Lõi
- **Dịch vụ:** `community-service` (LMS Community & Engagement Service)
- **Cổng dịch vụ (Port):** `8083`
- **Mục tiêu:** Quản trị toàn bộ các tương tác cộng đồng học tập: Đánh giá & nhận xét khóa học (Reviews & Ratings 1-5 sao), Diễn đàn thảo luận hỏi đáp dưới từng bài học (Lesson Threaded Q&A), Bản tin thông báo khóa học (Announcements), và kết nối đồng bộ OpenFeign sang `course-service` để xác thực khóa học/bài học.
- **Loại hình dịch vụ:** Headless RESTful Backend Microservice (Java 21 LTS, Spring Boot 3.3.4+).

---

## 2. Ngăn Xếp Kỹ Thuật (Technology Baseline)
- **Ngôn ngữ & Runtime:** Java 21 LTS, tương thích Java 25 LTS.
- **Framework:** Spring Boot 3.3.4+ (sẵn sàng lộ trình Spring Boot 4.x).
- **Concurrency:** Project Loom Virtual Threads kích hoạt (`spring.threads.virtual.enabled=true`). Tuyệt đối không dùng `synchronized` bao quanh blocking I/O (dùng `ReentrantLock` nếu cần).
- **Giao tiếp Đồng bộ (Inter-service Feign):** Spring Cloud OpenFeign `CourseClient` kết nối tới `http://localhost:8082` (hoặc cấu hình `services.course-url`), bọc Circuit Breaker Resilience4j (chiến lược Fail-Open có fallback giá trị mặc định cho các thông tin không quan trọng).
- **Cơ sở dữ liệu:** PostgreSQL 16 độc lập (`community_db`).
- **Connection Pool:** HikariCP `maximum-pool-size: 20-30`.
- **Database Migration:** Flyway (`src/main/resources/db/migration/V{n}__...sql`).
- **Exception Standard:** Chuẩn hóa RFC 7807 (`application/problem+json`) thông qua `GlobalExceptionHandler`.
- **Event-Driven Messaging:** RabbitMQ 3.12+ với Transactional Outbox Pattern (`outbox_events`) và Idempotent Consumer (`consumed_events`).

---

## 3. Bất Biến Nghiệp Vụ Quan Trọng Cần Ghi Nhớ
1. **Đánh giá Khóa học (Reviews):** Mỗi học viên chỉ được đánh giá 1 lần cho mỗi khóa học đã ghi danh. Điểm rating từ 1 đến 5 sao (`rating >= 1 && rating <= 5`). Khi có đánh giá mới, sinh event Outbox `lms.community.review.created`.
2. **Hỏi đáp Dưới Bài học (Lesson Q&A):** Câu hỏi thuộc về một bài học (`lesson_id`). Câu trả lời (`qa_answers`) có trường `author_role` (`STUDENT`, `INSTRUCTOR`, `ADMIN`) để làm nổi bật câu trả lời của Giảng viên/Admin.
3. **Bản tin Thông báo (Announcements):** Chỉ Giảng viên sở hữu khóa học (`instructor_id`) hoặc Admin mới có quyền phát hành thông báo cho khóa học đó.
4. **Ranh giới Dữ liệu:** Tuyệt đối không query cross-database. Tham chiếu sang `student_id`, `course_id`, `lesson_id` thuần túy dưới dạng `UUID`.

---

## 4. Danh Mục Kỹ Năng Cục Bộ Sẵn Dùng (.agents/skills)
Khi thực hiện các tác vụ phát triển trong repo này, AI luôn áp dụng các kỹ năng:
- **Tầng 1 (Kỷ luật Karpathy):** `karpathy-guidelines`, `think-before-coding`, `simplicity-first`, `surgical-changes`, `goal-driven-execution`.
- **Tầng 2 (Kỹ thuật & CSDL):** `spring-microservices-architect`, `flyway-database-engineer`, `rabbitmq-event-driven`.
- **Tầng 3 (Nghiệp vụ & Kiểm thử):** `community-domain-invariants`, `spring-boot-testing`.
