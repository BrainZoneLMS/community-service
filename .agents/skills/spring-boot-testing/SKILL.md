---
name: spring-boot-testing
description: Standards and guidelines for testing Spring Boot microservices with JUnit 5, Mockito, MockMvc, OpenFeign Mocking, RFC 7807 problem detail assertions, and test-first development.
license: MIT
---

# Spring Boot Testing — Kỹ Năng Kiểm Thử Tự Động Microservice (Community Service)

> Hướng dẫn kiểm thử tự động toàn diện theo chuẩn TDD thực chiến: Đảm bảo độ tin cậy của mã nguồn, kiểm thử mock OpenFeign client, và ngăn chặn lỗi hồi quy.

---

## 1. Các Tầng Kiểm Thử Bắt Buộc

1. **Unit Tests (Tầng Service / Domain Logic):**
   - Sử dụng JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`).
   - Kiểm thử logic nghiệp vụ: Ràng buộc điểm đánh giá (1-5 sao), kiểm tra quyền tác giả câu trả lời (`AuthorRole`), logic tạo thông báo.
   - Thời gian chạy < 500ms, không phụ thuộc CSDL hoặc Network.
2. **OpenFeign Client Mocking Tests:**
   - Trong môi trường test, Course Service có thể chưa chạy hoặc không khả dụng.
   - Sử dụng `@MockBean private CourseClient courseClient;` hoặc WireMock để giả lập phản hồi của `CourseClient`.
3. **Integration & WebMvc Tests (Tầng Controller & Endpoints):**
   - Sử dụng `@WebMvcTest` hoặc `@SpringBootTest(webEnvironment = RANDOM_PORT)`.
   - Kết hợp `@ActiveProfiles("test")` (sử dụng in-memory H2 database tại `src/test/resources/application-test.yml`).
   - Kiểm tra HTTP Status Codes (200, 201, 400, 404, 409, 422).
   - Xác thực cấu trúc response lỗi chuẩn RFC 7807 (`ProblemDetail`).

---

## 2. Mẫu Test Controller với MockMvc & Mock OpenFeign Client

```java
@WebMvcTest(PingController.class)
class PingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CourseClient courseClient;

    @Test
    @DisplayName("GET /api/v1/community/ping returns 200 and successful Feign call response")
    void shouldReturnPingSuccess() throws Exception {
        CourseInternalResponse mockCourse = CourseInternalResponse.builder()
            .id(UUID.randomUUID())
            .title("Mock Course for Test")
            .status("PUBLISHED")
            .build();

        when(courseClient.getCourseById(any(UUID.class))).thenReturn(mockCourse);

        mockMvc.perform(get("/api/v1/community/ping")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.database").value("CONNECTED"));
    }
}
```

---

## 3. Mẫu Test Kiểm Chứng RFC 7807 Cho BusinessRuleViolationException

```java
@Test
@DisplayName("Creating review with invalid rating returns 422 Unprocessable Entity")
void shouldReturn422WhenRatingIsInvalid() throws Exception {
    String invalidReviewJson = """
        {
            "courseId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
            "rating": 6,
            "comment": "Invalid rating"
        }
        """;

    mockMvc.perform(post("/api/v1/reviews")
            .contentType(MediaType.APPLICATION_JSON)
            .content(invalidReviewJson))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.type").value("https://lms.edu.vn/errors/business-rule-violation"))
        .andExpect(jsonPath("$.title").value("Business Rule Violation"));
}
```

---

## 4. Lệnh Kiểm Chứng Chuẩn
Mọi thay đổi mã nguồn trước khi kết thúc tác vụ phải được xác nhận bằng:
```bash
mvn test
```
Đảm bảo 100% test cases đạt màu xanh (Tests run: N, Failures: 0, Errors: 0).
