# Community & Engagement Service (LMS Microservices)

Dịch vụ quản trị Đánh giá nhận xét khóa học (Reviews & Ratings), Diễn đàn thảo luận hỏi đáp dưới bài học (Lesson Threaded Q&A), Bản tin thông báo (Announcements) & Giao tiếp liên dịch vụ qua OpenFeign với Course Service thuộc kiến trúc Microservices LMS.

## 1. Thông số Kỹ thuật & Công nghệ
- **Cổng dịch vụ (Server Port):** `8083`
- **Nền tảng:** Java 21 LTS, Spring Boot 3.3.4, Project Loom Virtual Threads (`spring.threads.virtual.enabled=true`)
- **Giao tiếp liên dịch vụ (Inter-service Communication):** Spring Cloud OpenFeign `CourseClient` (`http://localhost:8082`)
- **Cơ sở dữ liệu:** PostgreSQL 16 (`community_db`)
- **Quản lý Migration:** Flyway V1 (`db/migration/V1__init_community_schema.sql`)
- **Giám sát & Độ tin cậy:** Spring Boot Actuator, RFC 7807 Problem Details

## 2. Tài liệu Ngữ cảnh & Đặc tả Kỹ thuật
* **[CONTEXT_SPECIFICATION.md](docs/CONTEXT_SPECIFICATION.md):** Bản đặc tả ngữ cảnh toàn diện trích xuất từ `@brainstorm` (Ranh giới, Use Cases, Bất biến nghiệp vụ, ERD CSDL, Hợp đồng API, RabbitMQ Outbox Events, Resilience4j, Caching Redis, và Gap Analysis).
* **[API_AND_EVENTS_CHEATSHEET.md](docs/API_AND_EVENTS_CHEATSHEET.md):** Bản tra cứu nhanh toàn bộ 22 endpoints (Public/Internal), Request/Response Payloads JSON mẫu, RabbitMQ Topic Events, và từ điển mã lỗi RFC 7807.

## 3. Cấu trúc Thư mục Dự án
```text
community-service/
├── .github/workflows/ci.yml       # GitHub Actions CI pipeline
├── docs/                          # Hồ sơ ngữ cảnh kỹ thuật độc lập
│   ├── CONTEXT_SPECIFICATION.md   # Đặc tả kiến trúc & nghiệp vụ chi tiết
│   └── API_AND_EVENTS_CHEATSHEET.md # Tra cứu nhanh REST APIs & Events
├── src/
│   ├── main/
│   │   ├── java/vn/edu/lms/community/
│   │   │   ├── client/            # OpenFeign CourseClient
│   │   │   ├── controller/        # PingController
│   │   │   ├── domain/            # Entities (CourseReview, LessonQuestion, QaAnswer, ...)
│   │   │   ├── dto/               # Response DTOs
│   │   │   ├── exception/         # RFC 7807 GlobalExceptionHandler
│   │   │   └── repository/        # Spring Data JPA Repositories
│   │   └── resources/
│   │       ├── application.yml    # Cấu hình chính (Port 8083, community_db, course-url)
│   │       └── db/migration/      # Flyway SQL script V1
│   └── test/                      # Unit & MockMvc Integration Tests
├── Dockerfile                     # Multi-stage Dockerfile (Temurin 21)
├── pom.xml                        # Maven configuration
└── README.md
```

## 3. Hướng dẫn Khởi chạy Cục bộ (Local Development)

### 3.1. Yêu cầu Tiên quyết
- JDK 21 LTS cài đặt trên máy
- Apache Maven 3.9+
- PostgreSQL 16 đang chạy tại cổng `5432` với database `community_db`
- Course Service đang chạy tại cổng `8082` (hoặc mock/offline với graceful fallback)

### 3.2. Lệnh Biên dịch & Chạy Test
```bash
# Kiểm tra và chạy toàn bộ unit & integration tests
mvn clean test

# Đóng gói file JAR
mvn package -DskipTests
```

### 3.3. Khởi chạy Ứng dụng
```bash
mvn spring-boot:run
```

Hoặc qua Docker:
```bash
docker build -t lms-community-service:1.0.0 .
docker run -p 8083:8083 lms-community-service:1.0.0
```

## 4. Danh sách Endpoints Chính

| Phương thức | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/actuator/health` | Kiểm tra sức khỏe container (Actuator Health) |
| `GET` | `/api/v1/community/ping` | Ping kiểm tra kết nối CSDL và Feign call sang `course-service` |
