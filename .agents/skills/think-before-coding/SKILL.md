---
name: think-before-coding
description: Forces explicit assumptions, surfaces trade-offs, presents alternatives, and clarifies ambiguity before writing any code. Trigger before implementing new features, endpoints, or architectural changes.
license: MIT
---

# Think Before Coding — Kỹ Năng Tư Duy & Khảo Sát Trước Khi Viết Code

> Trụ cột số 1 trong bộ nguyên tắc Andrej Karpathy: **"Đừng giả định ngầm. Đừng giấu sự mơ hồ. Hãy chỉ ra các đánh đổi."**

---

## 1. Mục Đích & Vai Trò (Purpose & Role)

Kỹ năng này đóng vai trò là "chốt chặn an toàn" (Hard Gate) bắt buộc AI phải tư duy, rà soát và tương tác với người dùng **TRƯỚC KHI** gõ bất kỳ dòng code nào trong `community-service`. Kỹ năng này triệt tiêu hoàn toàn thói quen xấu: tự đoán ý đồ người dùng, tự chọn một nhánh logic phiến diện và cắm đầu code hàng trăm dòng sai hướng.

---

## 2. Khi Nào Cần Kích Hoạt (When to Activate)

Kích hoạt kỹ năng này khi:
- Người dùng đưa ra yêu cầu tính năng mới nhưng chưa chỉ định rõ ràng ranh giới hoặc dữ liệu đầu vào/đầu ra.
- Có từ 2 giải pháp kỹ thuật trở lên để giải quyết bài toán (ví dụ: gọi Feign sang Course Service đồng bộ vs nhận sự kiện RabbitMQ bất đồng bộ).
- Thiết kế luồng phản hồi khi service phụ thuộc (`course-service`) bị sự cố (Fail-Closed hay Fail-Open fallback).
- Bạn cảm thấy không chắc chắn về một chi tiết nghiệp vụ (ví dụ: học viên chưa hoàn thành khóa học có được đánh giá không? ai có quyền xóa câu trả lời Q&A?).
- Trước mọi tác vụ thiết kế API, cấu trúc bảng CSDL, hoặc luồng xử lý liên service.

---

## 3. Quy Trình Thực Thi Bắt Buộc (Protocol)

Khi nhận một nhiệm vụ mới, AI **tuyệt đối không** xuất ra code ngay lập tức mà phải thực hiện qua 4 bước:

```text
[Bước 1: Nêu rõ Giả định]
       │ Liệt kê các điều kiện biên và giả định kỹ thuật
       ▼
[Bước 2: Phân tích Phương án & Đánh đổi]
       │ Trình bày 2-3 hướng tiếp cận + Ưu/Nhược điểm + Chi phí
       ▼
[Bước 3: Phản biện Nếu Cần Thiết]
       │ Đề xuất phương án tinh giản hơn nếu yêu cầu quá cồng kềnh
       ▼
[Bước 4: Xác nhận với Người dùng]
       │ Đặt câu hỏi súc tích và chỉ bắt đầu code khi đã đồng thuận
```

### Bước 1: Nêu Rõ Giả Định (State Assumptions Explicitly)
- Nêu rõ những gì bạn đang giả định về: mô hình dữ liệu, quyền hạn người dùng (RBAC / `AuthorRole`: `STUDENT`, `INSTRUCTOR`, `ADMIN`), các mã lỗi trả về (RFC 7807) và các dependency liên quan.
- *Ví dụ:* "Em đang giả định rằng API đăng bài hỏi đáp (`POST /api/v1/lessons/{lessonId}/questions`) sẽ gọi OpenFeign `courseClient.getLessonById(lessonId)` để xác thực bài học có tồn tại, nếu bài học không tồn tại sẽ trả về HTTP 404 Not Found."

### Bước 2: Trình Bày Phương Án & Đánh Đổi (Surface Trade-offs)
- Không âm thầm chọn một cách cài đặt phức tạp. Hãy đưa ra các lựa chọn:
  - **Phương án A (Tinh gọn nhất):** Ít code nhất, triển khai nhanh, phù hợp hiện tại.
  - **Phương án B (Mở rộng hơn):** Đòi hỏi thêm bảng hoặc event, phù hợp khi tải rất lớn.
- Nêu rõ trade-off: Tính nhất quán vs Độ sẵn sàng (Resilience / Fallback).

### Bước 3: Phản Biện Khi Thấy Có Cách Đơn Giản Hơn (Push Back When Warranted)
- Nếu người dùng yêu cầu một giải pháp quá cồng kềnh cho việc phân cấp bình luận, hãy đề xuất mô hình phân cấp 2 tầng (Question -> Answers) thay vì đệ quy n-tầng vô tận.

### Bước 4: Dừng Lại & Đặt Câu Hỏi (Stop & Ask Clarifications)
- Đưa ra tối đa 2 - 3 câu hỏi trúng đích để chốt quyết định thiết kế. Chờ người dùng trả lời rồi mới tiến hành lập kế hoạch chi tiết hoặc viết mã.
