---
name: rabbitmq-event-driven
description: Specialized in RabbitMQ event-driven messaging, standard event naming (lms.community.review.*), message envelopes, Transactional Outbox pattern, and idempotent consumption for Community Service.
license: MIT
---

# RabbitMQ Event-Driven — Kỹ Năng Thiết Kế & Lập Trình Sự Kiện RabbitMQ (Community Service)

> Chuyên gia truyền thông bất đồng bộ và nhất quán dữ liệu phân tán (Eventual Consistency) qua **RabbitMQ 3.12+** cho `community-service`.

---

## 1. Quy Ước Đặt Tên Event & Routing Key Chuẩn Hóa

Cấu trúc Routing Key chuẩn:
$$\mathbf{lms.\langle domain \rangle.\langle entity \rangle.\langle action \rangle}$$

### Danh mục Sự kiện Chính:
| Routing Key | Vai Trò | Tên Sự Kiện | Mục Đích |
| :--- | :--- | :--- | :--- |
| `lms.community.review.created` | Publisher | `REVIEW_CREATED` | Khi học viên gửi đánh giá mới $\rightarrow$ Course Service tính lại rating trung bình |
| `lms.community.question.created` | Publisher | `QUESTION_CREATED` | Có câu hỏi mới dưới bài học $\rightarrow$ Notification Service báo cho Giảng viên |
| `lms.course.course.published` | Consumer | `COURSE_PUBLISHED` | Nhận biết khóa học mới để đồng bộ nếu cần |

---

## 2. Cấu Trúc Message Envelope Chuẩn (Event Envelope)

Mọi payload sự kiện phải tuân theo nguyên tắc **Event-Carried State Transfer (ECST)**:

```json
{
  "eventId": "e2a14567-91bc-4c22-b889-123456789abc",
  "eventType": "REVIEW_CREATED",
  "routingKey": "lms.community.review.created",
  "aggregateId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "timestamp": "2026-09-30T04:00:00Z",
  "version": "1.0",
  "producer": "community-service",
  "payload": {
    "reviewId": "a1b2c3d4-e5f6-7890-1234-56789abcdef0",
    "courseId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
    "studentId": "b2c3d4e5-f6a7-8901-2345-6789abcdef01",
    "rating": 5,
    "comment": "Khóa học rất chi tiết và thực tế!"
  }
}
```

---

## 3. Transactional Outbox Pattern & Idempotent Consumer

1. **Transactional Outbox (`outbox_events`):**
   - Khi lưu review mới $\rightarrow$ Lưu đồng thời bản ghi sự kiện vào bảng `outbox_events` trong cùng một Database Transaction.
   - Background worker đọc các sự kiện `PENDING` và đẩy lên RabbitMQ Topic Exchange `lms.events`.
2. **Idempotent Consumer (`consumed_events`):**
   - Khi tiêu thụ sự kiện từ RabbitMQ (ví dụ: sự kiện từ auth hoặc course), trước khi xử lý phải kiểm tra:
     ```sql
     SELECT 1 FROM consumed_events WHERE event_id = :eventId
     ```
   - Nếu đã tồn tại $\rightarrow$ Bỏ qua (ACK message), tránh việc xử lý lặp lại dữ liệu khi RabbitMQ retry.
