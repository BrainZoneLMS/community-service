package vn.edu.lms.community.e2e;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.community.client.CourseClient;
import vn.edu.lms.community.client.dto.CourseInternalResponse;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class BaseE2ETest {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @MockBean
    protected CourseClient courseClient;

    protected static final UUID COURSE_ID = UUID.fromString("9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d");
    protected static final UUID LESSON_ID = UUID.fromString("7e1a2b3c-4d5e-6f7a-8b9c-0d1e2f3a4b5d");
    protected static final UUID STUDENT_ID = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");
    protected static final UUID OTHER_STUDENT_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    protected static final UUID INSTRUCTOR_ID = UUID.fromString("999e4567-e89b-12d3-a456-426614174000");
    protected static final UUID ADMIN_ID = UUID.fromString("a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d");

    @BeforeEach
    void setupMockCourseClient() {
        CourseInternalResponse mockCourse = new CourseInternalResponse(
                COURSE_ID,
                INSTRUCTOR_ID,
                UUID.randomUUID(),
                "Lập trình Microservices toàn diện với Spring Boot & Java 21",
                "lap-trinh-microservices-toan-dien",
                BigDecimal.valueOf(299000),
                false,
                "INTERMEDIATE",
                "SEQUENTIAL",
                "PUBLISHED",
                5,
                20,
                7200,
                BigDecimal.valueOf(4.8),
                150
        );
        when(courseClient.getCourseById(eq(COURSE_ID))).thenReturn(mockCourse);
    }
}
