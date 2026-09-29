package vn.edu.lms.community.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.lms.community.client.CourseClient;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CourseClient courseClient;

    @Test
    @DisplayName("GET /api/v1/community/ping - Trả về HTTP 200 OK, trạng thái UP, CSDL CONNECTED và Feign sang Course Service thành công")
    void testPingEndpoint_ReturnsHttp200AndValidJson() throws Exception {
        Map<String, Object> mockCoursePing = new LinkedHashMap<>();
        mockCoursePing.put("service", "course-service");
        mockCoursePing.put("status", "UP");
        mockCoursePing.put("port", 8082);

        when(courseClient.ping()).thenReturn(mockCoursePing);

        mockMvc.perform(get("/api/v1/community/ping")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("community-service"))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.port").value(8083))
                .andExpect(jsonPath("$.database").exists())
                .andExpect(jsonPath("$.courseServiceFeign.status").value("CONNECTED"))
                .andExpect(jsonPath("$.courseServiceFeign.targetService").value("course-service"))
                .andExpect(jsonPath("$.courseServiceFeign.courseResponse.service").value("course-service"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @DisplayName("GET /api/v1/community/ping - Khi Course Service offline, Ping vẫn trả về HTTP 200 và đánh dấu Feign UNAVAILABLE")
    void testPingEndpoint_WhenCourseServiceOffline_ReturnsHttp200WithUnavailableFeign() throws Exception {
        when(courseClient.ping()).thenThrow(new RuntimeException("Connection refused: /api/v1/courses/ping"));

        mockMvc.perform(get("/api/v1/community/ping")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("community-service"))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.port").value(8083))
                .andExpect(jsonPath("$.courseServiceFeign.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.courseServiceFeign.error").exists());
    }
}
