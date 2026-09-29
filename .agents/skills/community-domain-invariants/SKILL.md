---
name: community-domain-invariants
description: Guards and enforces core community and engagement business invariants (1-5 star reviews, 1 review per enrolled student, author roles STUDENT/INSTRUCTOR/ADMIN, lesson threaded Q&A, and announcements).
license: MIT
---

# Community Domain Invariants — Kỹ Năng Bảo Vệ Bất Biến Nghiệp Vụ Cộng Đồng

> Chuyên gia kiểm soát tính toàn vẹn nghiệp vụ cho `community-service`, loại bỏ triệt để tình trạng AI suy đoán sai quy tắc kinh doanh hoặc tạo ra logic mâu thuẫn với thiết kế hệ thống.

---

## 1. Trụ Cột Quy Tắc Nghiệp Vụ Bất Biến Cộng Đồng & Tương Tác

### 1.1. Quy Tắc Đánh Giá Khóa Học (Reviews & Ratings)
1. **Thang Điểm Đánh Giá:**
   - Điểm số đánh giá bắt buộc phải là số nguyên từ 1 đến 5 sao:
     $$1 \le \text{rating} \le 5$$
   - Nếu ngoài khoảng này $\rightarrow$ Ném lỗi validation `HTTP 400 Bad Request` hoặc `BusinessRuleViolationException("BR-COMMUNITY-02", "Điểm đánh giá phải từ 1 đến 5 sao")`.
2. **Quy Tắc Độc Nhất Cho Mỗi Học Viên:**
   - Mỗi học viên (`student_id`) chỉ được phép tạo duy nhất **01 bài đánh giá** cho một khóa học (`course_id`).
   - Nếu học viên đã đánh giá $\rightarrow$ Chỉ được phép cập nhật (`PUT /api/v1/reviews/{id}`) nội dung và số sao, không được tạo thêm bản ghi mới.
3. **Điều Kiện Ghi Danh Trước Khi Đánh Giá:**
   - Học viên phải đã ghi danh hợp lệ vào khóa học mới được phép gửi đánh giá.

### 1.2. Diễn Đàn Hỏi Đáp Dưới Bài Học (Lesson Threaded Q&A)
1. **Ranh Giới Bài Học:**
   - Mỗi câu hỏi (`LessonQuestion`) bắt buộc gắn liền với một `lesson_id` hợp lệ.
2. **Phân Cấp & Vai Trò Tác Giả (`AuthorRole`):**
   - Các câu trả lời (`QaAnswer`) phân định rõ vai trò của người trả lời:
     - `STUDENT`: Học viên cùng lớp thảo luận.
     - `INSTRUCTOR`: Giảng viên trực tiếp giảng dạy khóa học (cần được làm nổi bật huy hiệu Instructor trên giao diện).
     - `ADMIN`: Quản trị viên hệ thống.
3. **Quyền Chỉnh Sửa & Xóa:**
   - Học viên chỉ có quyền chỉnh sửa / xóa câu hỏi hoặc câu trả lời của chính mình.
   - Giảng viên và Admin có quyền kiểm duyệt hoặc ẩn các câu hỏi vi phạm tiêu chuẩn cộng đồng.

### 1.3. Bản Tin Thông Báo Khóa Học (Announcements)
- Chỉ Giảng viên phụ trách khóa học (`instructor_id`) hoặc Admin mới có quyền phát hành bản tin thông báo (`Announcement`) tới toàn thể học viên của khóa học.
- Học viên không có quyền tạo thông báo, chỉ có quyền xem.

---

## 2. Checklist Kiểm Tra Bất Biến Nghiệp Vụ Trước Khi Nghiệm Thu
- [ ] Điểm số review có được kiểm tra chặt chẽ trong khoảng 1..5 sao không?
- [ ] Ràng buộc duy nhất 1 review/học viên/khóa học có được bảo vệ ở cả tầng logic và tầng DB constraint không?
- [ ] Câu hỏi Q&A có liên kết đúng với `lesson_id` không?
- [ ] Trường `author_role` có được xác thực chính xác khi tạo câu trả lời không?
- [ ] Phân quyền tạo bản tin `Announcement` có kiểm tra đúng vai trò Giảng viên/Admin không?
