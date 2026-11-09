package vn.edu.lms.community.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import vn.edu.lms.community.client.dto.CourseInternalResponse;
import vn.edu.lms.community.domain.entity.Announcement;
import vn.edu.lms.community.domain.entity.OutboxEvent;
import vn.edu.lms.community.repository.AnnouncementRepository;
import vn.edu.lms.community.repository.OutboxEventRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("Course Announcement E2E Integration Tests (Endpoints #17 - #21)")
class AnnouncementE2ETest extends BaseE2ETest {

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Nested
    @DisplayName("17. POST /api/v1/instructor/courses/{courseId}/announcements")
    class CreateAnnouncementTests {

        @Test
        @DisplayName("Giảng viên tạo bản tin thông báo khóa học thành công")
        void testCreateAnnouncement_ByInstructor_Success() throws Exception {
            String payload = """
                {
                    "title": "Thông báo kiểm tra giữa kỳ",
                    "content": "Các bạn học viên lưu ý thời gian làm bài kiểm tra trắc nghiệm vào cuối tuần."
                }
                """;

            MvcResult result = mockMvc.perform(post("/api/v1/instructor/courses/{courseId}/announcements", COURSE_ID)
                            .header("X-User-Id", INSTRUCTOR_ID.toString())
                            .header("X-User-Roles", "ROLE_INSTRUCTOR")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.title").value("Thông báo kiểm tra giữa kỳ"))
                    .andExpect(jsonPath("$.data.content").value("Các bạn học viên lưu ý thời gian làm bài kiểm tra trắc nghiệm vào cuối tuần."))
                    .andExpect(jsonPath("$.data.isEdited").value(false))
                    .andReturn();

            JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
            UUID createdId = UUID.fromString(root.path("data").path("id").asText());

            // Verify Outbox Event created
            List<OutboxEvent> outboxEvents = outboxEventRepository.findAll();
            boolean eventFound = outboxEvents.stream().anyMatch(e ->
                    "ANNOUNCEMENT_POSTED".equals(e.getEventType()) &&
                    "COURSE_ANNOUNCEMENT".equals(e.getAggregateType()) &&
                    createdId.equals(e.getAggregateId()));
            assertThat(eventFound).isTrue();
        }

        @Test
        @DisplayName("Admin tạo bản tin thông báo khóa học thành công (Admin Override)")
        void testCreateAnnouncement_ByAdmin_Success() throws Exception {
            String payload = """
                {
                    "title": "Thông báo bảo trì từ Quản trị viên",
                    "content": "Hệ thống sẽ bảo trì vào 00:00 Chủ nhật."
                }
                """;

            mockMvc.perform(post("/api/v1/instructor/courses/{courseId}/announcements", COURSE_ID)
                            .header("X-User-Id", ADMIN_ID.toString())
                            .header("X-User-Roles", "ROLE_ADMIN")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.title").value("Thông báo bảo trì từ Quản trị viên"));
        }

        @Test
        @DisplayName("Giảng viên khác không sở hữu khóa học bị từ chối 403 Forbidden")
        void testCreateAnnouncement_NonOwningInstructor_Forbidden() throws Exception {
            UUID otherInstructorId = UUID.randomUUID();
            String payload = """
                {
                    "title": "Thông báo trái phép",
                    "content": "Nội dung không hợp lệ"
                }
                """;

            mockMvc.perform(post("/api/v1/instructor/courses/{courseId}/announcements", COURSE_ID)
                            .header("X-User-Id", otherInstructorId.toString())
                            .header("X-User-Roles", "ROLE_INSTRUCTOR")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Học viên cố tình tạo thông báo bị cấm 403 Forbidden")
        void testCreateAnnouncement_ByStudent_Forbidden() throws Exception {
            String payload = """
                {
                    "title": "Học viên tạo thông báo",
                    "content": "Nội dung vi phạm quyền"
                }
                """;

            mockMvc.perform(post("/api/v1/instructor/courses/{courseId}/announcements", COURSE_ID)
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Khóa học chưa PUBLISHED từ chối tạo thông báo 403 Forbidden")
        void testCreateAnnouncement_CourseNotPublished_Forbidden() throws Exception {
            UUID draftCourseId = UUID.randomUUID();
            CourseInternalResponse draftCourse = new CourseInternalResponse(
                    draftCourseId,
                    INSTRUCTOR_ID,
                    UUID.randomUUID(),
                    "Khóa học nháp",
                    "khoa-hoc-nhap",
                    BigDecimal.ZERO,
                    true,
                    "BEGINNER",
                    "SEQUENTIAL",
                    "DRAFT",
                    1,
                    1,
                    600,
                    BigDecimal.ZERO,
                    0
            );
            when(courseClient.getCourseById(eq(draftCourseId))).thenReturn(draftCourse);

            String payload = """
                {
                    "title": "Thông báo khóa học nháp",
                    "content": "Không thể thông báo khi khóa học chưa phát hành"
                }
                """;

            mockMvc.perform(post("/api/v1/instructor/courses/{courseId}/announcements", draftCourseId)
                            .header("X-User-Id", INSTRUCTOR_ID.toString())
                            .header("X-User-Roles", "ROLE_INSTRUCTOR")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("18. GET /api/v1/courses/{courseId}/announcements")
    class GetAnnouncementsTests {

        @Test
        @DisplayName("Lấy danh sách thông báo công khai có phân trang thành công")
        void testGetAnnouncements_Success() throws Exception {
            Announcement a1 = Announcement.builder()
                    .courseId(COURSE_ID)
                    .instructorId(INSTRUCTOR_ID)
                    .title("Thông báo 1")
                    .content("Nội dung thông báo 1")
                    .isEdited(false)
                    .isDeleted(false)
                    .build();
            announcementRepository.save(a1);

            mockMvc.perform(get("/api/v1/courses/{courseId}/announcements", COURSE_ID)
                            .param("page", "0")
                            .param("size", "10")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.content").isArray());
        }
    }

    @Nested
    @DisplayName("19. GET /api/v1/courses/{courseId}/announcements/{id}")
    class GetAnnouncementByIdTests {

        @Test
        @DisplayName("Truy vấn thông báo thành công trả về 200 OK")
        void testGetAnnouncementById_Success() throws Exception {
            Announcement announcement = Announcement.builder()
                    .courseId(COURSE_ID)
                    .instructorId(INSTRUCTOR_ID)
                    .title("Thông báo chi tiết")
                    .content("Nội dung chi tiết thông báo")
                    .isEdited(false)
                    .isDeleted(false)
                    .build();
            Announcement saved = announcementRepository.save(announcement);

            mockMvc.perform(get("/api/v1/courses/{courseId}/announcements/{id}", COURSE_ID, saved.getId())
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.id").value(saved.getId().toString()))
                    .andExpect(jsonPath("$.data.title").value("Thông báo chi tiết"));
        }

        @Test
        @DisplayName("Truy vấn thông báo không tồn tại trả về 404 Not Found")
        void testGetAnnouncementById_NotFound() throws Exception {
            mockMvc.perform(get("/api/v1/courses/{courseId}/announcements/{id}", COURSE_ID, UUID.randomUUID())
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("20. PUT /api/v1/instructor/courses/{courseId}/announcements/{id}")
    class UpdateAnnouncementTests {

        @Test
        @DisplayName("Giảng viên cập nhật thông báo thành công (isEdited = true)")
        void testUpdateAnnouncement_ByInstructor_Success() throws Exception {
            Announcement announcement = Announcement.builder()
                    .courseId(COURSE_ID)
                    .instructorId(INSTRUCTOR_ID)
                    .title("Tiêu đề cũ")
                    .content("Nội dung cũ")
                    .isEdited(false)
                    .isDeleted(false)
                    .build();
            Announcement saved = announcementRepository.save(announcement);

            String payload = """
                {
                    "title": "Tiêu đề mới đã chỉnh sửa",
                    "content": "Nội dung mới đã chỉnh sửa"
                }
                """;

            mockMvc.perform(put("/api/v1/instructor/courses/{courseId}/announcements/{id}", COURSE_ID, saved.getId())
                            .header("X-User-Id", INSTRUCTOR_ID.toString())
                            .header("X-User-Roles", "ROLE_INSTRUCTOR")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.title").value("Tiêu đề mới đã chỉnh sửa"))
                    .andExpect(jsonPath("$.data.isEdited").value(true));
        }

        @Test
        @DisplayName("Học viên cập nhật thông báo bị từ chối 403 Forbidden")
        void testUpdateAnnouncement_ByStudent_Forbidden() throws Exception {
            String payload = """
                {
                    "title": "Sửa thông báo trái phép",
                    "content": "Nội dung hack"
                }
                """;

            mockMvc.perform(put("/api/v1/instructor/courses/{courseId}/announcements/{id}", COURSE_ID, UUID.randomUUID())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("21. DELETE /api/v1/instructor/courses/{courseId}/announcements/{id}")
    class DeleteAnnouncementTests {

        @Test
        @DisplayName("Giảng viên xóa mềm thông báo thành công")
        void testDeleteAnnouncement_ByInstructor_Success() throws Exception {
            Announcement announcement = Announcement.builder()
                    .courseId(COURSE_ID)
                    .instructorId(INSTRUCTOR_ID)
                    .title("Thông báo cần xóa")
                    .content("Nội dung cần xóa")
                    .isEdited(false)
                    .isDeleted(false)
                    .build();
            Announcement saved = announcementRepository.save(announcement);

            mockMvc.perform(delete("/api/v1/instructor/courses/{courseId}/announcements/{id}", COURSE_ID, saved.getId())
                            .header("X-User-Id", INSTRUCTOR_ID.toString())
                            .header("X-User-Roles", "ROLE_INSTRUCTOR")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // Verify soft-deleted: querying this announcement returns 404
            mockMvc.perform(get("/api/v1/courses/{courseId}/announcements/{id}", COURSE_ID, saved.getId())
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("Học viên xóa thông báo bị từ chối 403 Forbidden")
        void testDeleteAnnouncement_ByStudent_Forbidden() throws Exception {
            mockMvc.perform(delete("/api/v1/instructor/courses/{courseId}/announcements/{id}", COURSE_ID, UUID.randomUUID())
                            .header("X-User-Id", STUDENT_ID.toString())
                            .header("X-User-Roles", "ROLE_STUDENT")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }
    }
}
