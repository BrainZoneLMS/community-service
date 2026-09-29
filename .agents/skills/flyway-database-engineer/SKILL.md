---
name: flyway-database-engineer
description: Specialized in PostgreSQL community_db architecture, Flyway versioned migrations, indexing for reviews and Q&A hierarchy, and schema integrity in Community Service.
license: MIT
---

# Flyway Database Engineer — Kỹ Năng Thiết Kế Cơ Sở Dữ Liệu PostgreSQL & Flyway (Community Service)

> Chuyên gia thiết kế lược đồ dữ liệu và quản trị migration phiên bản qua **Flyway** trên **PostgreSQL 16** cho `community_db`.

---

## 1. Nguyên Tắc Bất Di Bất Dịch: Database-per-service (`community_db`)

1. **CSDL Độc Lập Hoàn Toàn:**
   - CSDL của service: `community_db`.
   - Các bảng cốt lõi: `course_reviews`, `lesson_questions`, `qa_answers`, `announcements`, `outbox_events`, `consumed_events`.
2. **Không Cross-Database Foreign Keys:**
   - Các trường `student_id`, `course_id`, `lesson_id` đều là `UUID` logic tham chiếu thuần túy, tuyệt đối không tạo Foreign Key vật lý sang database của auth-service hay course-service.
3. **Ràng Buộc Độc Nhất (Unique Constraints):**
   - Bảng `course_reviews` có ràng buộc `UNIQUE (course_id, student_id)` để đảm bảo mỗi học viên chỉ được đánh giá 1 lần cho mỗi khóa học.

---

## 2. Chuẩn Mực Quản Trị Migration Phiên Bản Qua Flyway

Mọi thay đổi cấu trúc bảng CSDL phải được viết thành script SQL lưu tại:
`src/main/resources/db/migration/`

### Quy ước Đặt tên Script:
- `V1__init_community_schema.sql`: Khởi tạo bảng, khóa chính, khóa ngoại nội bộ, indexes.
- `V2__seed_initial_data.sql`: Dữ liệu thông báo hoặc review mẫu nếu cần.
- `V3__add_{feature}_columns.sql`: Thêm cột mới theo yêu cầu tính năng.

### Mẫu Thiết Kế Chỉ Mục Tối Ưu (Indexing Strategy):
```sql
-- Tối ưu hóa truy vấn danh sách đánh giá của một khóa học:
CREATE INDEX idx_reviews_course_id ON course_reviews (course_id);

-- Tối ưu hóa truy vấn câu hỏi Q&A theo bài học:
CREATE INDEX idx_questions_lesson_id ON lesson_questions (lesson_id);

-- Foreign Key nội bộ giữa QaAnswer và LessonQuestion:
CREATE INDEX idx_answers_question_id ON qa_answers (question_id);

-- Tối ưu lọc thông báo khóa học:
CREATE INDEX idx_announcements_course_id ON announcements (course_id);
```

---

## 3. Quy Tắc Viết SQL Script Flyway An Toàn
1. **Không sửa đổi file migration đã chạy (Immutable Scripts):**
   - Một khi file `V{n}__...sql` đã được commit và chạy trên môi trường test/staging, tuyệt đối không sửa nội dung file đó. Mọi thay đổi phải tạo file `V{n+1}__...sql` mới.
2. **Sử dụng lệnh an toàn (Idempotent DDL):**
   - Sử dụng `CREATE EXTENSION IF NOT EXISTS "pgcrypto";`
   - Đảm bảo các kiểu ENUM / VARCHAR nhất quán với `AuthorRole` (`STUDENT`, `INSTRUCTOR`, `ADMIN`) và `OutboxStatus` (`PENDING`, `PUBLISHED`, `FAILED`).
