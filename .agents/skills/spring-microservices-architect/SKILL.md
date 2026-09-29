---
name: spring-microservices-architect
description: Specialized in designing and coding Java 21 LTS and Spring Boot microservices for Community Service utilizing Virtual Threads (Loom), OpenFeign CourseClient, Resilience4j circuit breaker fallbacks, and RFC 7807 problem details.
license: MIT
---

# Spring Microservices Architect — Kỹ Năng Thiết Kế & Lập Trình Community Service (Spring Boot / Java 21)

> Chuyên gia kiến trúc và lập trình backend cho `community-service` (Port 8083), bám sát các quyết định kiến trúc phân tán, giao tiếp liên service qua OpenFeign và khả năng chịu lỗi Circuit Breaker.

---

## 1. Ngăn Xếp Công Nghệ Chuẩn (Technology Baseline)

- **Ngôn ngữ & Runtime:** Java 21 LTS (sẵn sàng tương thích Java 25 LTS).
- **Framework:** Spring Boot 3.3.4+ (sẵn sàng lộ trình Spring Boot 4.x).
- **Concurrency Model:** Virtual Threads (Project Loom) kích hoạt toàn diện:
  ```yaml
  spring:
    threads:
      virtual:
        enabled: true
  ```
- **Inter-service Sync:** Spring Cloud OpenFeign (`@EnableFeignClients`) kết nối tới Course Service (`CourseClient`).
- **Resilience Strategy:** Resilience4j Circuit Breaker với chiến lược **Fail-Open**:
  - Khi Course Service bị lỗi hoặc offline $\rightarrow$ Fallback trả về thông tin khóa học cơ bản / mặc định kèm log cảnh báo, không làm gián đoạn trải nghiệm đọc bình luận của học viên.
- **Exception Format:** Chuẩn hóa RFC 7807 (`application/problem+json`) thông qua `GlobalExceptionHandler`.

---

## 2. Quy Tắc Kỹ Thuật Bắt Buộc Trong Community Service

### 2.1. Cấu Hình & Tối Ưu Virtual Threads (Project Loom)
1. **Tránh Thread Pinning:**
   - Tuyệt đối không dùng `synchronized` bao quanh blocking I/O (truy vấn DB `community_db`, gọi Feign client sang Course Service).
   - Dùng `ReentrantLock` nếu cần khóa đồng bộ trong bộ nhớ.
2. **Cấu hình HikariCP Pool Size:**
   - Khống chế connection pool: `maximum-pool-size: 20` đến `30` để tránh cạn kiệt tài nguyên PostgreSQL khi có hàng ngàn Virtual Threads đồng thời.

### 2.2. Giao Tiếp OpenFeign Sang Course Service (`CourseClient`)
- Khai báo Feign Client kết nối tới `services.course-url` (mặc định `http://localhost:8082`):
  ```java
  @FeignClient(name = "course-service", url = "${services.course-url:http://localhost:8082}")
  public interface CourseClient {

      @GetMapping("/internal/courses/{id}")
      CourseInternalResponse getCourseById(@PathVariable("id") UUID id);

      @GetMapping("/internal/lessons/{id}")
      LessonInternalResponse getLessonById(@PathVariable("id") UUID id);
  }
  ```
- **Xử lý Ngoại lệ Feign:** Bọc lời gọi Feign hoặc xử lý `FeignException.NotFound` (chuyển thành 404 phù hợp) và lỗi kết nối (fallback dữ liệu an toàn nếu là luồng đọc).

### 2.3. Chuẩn Hóa Lỗi Theo RFC 7807 (`GlobalExceptionHandler`)
Mọi ngoại lệ nghiệp vụ (`ResourceNotFoundException`, `BusinessRuleViolationException`, lỗi validation) phải trả về `ProblemDetail`:

```java
@ExceptionHandler(BusinessRuleViolationException.class)
public ProblemDetail handleBusinessViolation(BusinessRuleViolationException ex, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
    problem.setType(URI.create("https://lms.edu.vn/errors/business-rule-violation"));
    problem.setTitle("Business Rule Violation");
    problem.setProperty("ruleCode", ex.getRuleCode()); // e.g. BR-COMMUNITY-01
    problem.setProperty("timestamp", Instant.now());
    problem.setProperty("path", request.getRequestURI());
    return problem;
}
```
