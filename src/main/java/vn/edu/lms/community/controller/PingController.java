package vn.edu.lms.community.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.lms.community.client.CourseClient;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/community")
@RequiredArgsConstructor
public class PingController {

    private final DataSource dataSource;
    private final CourseClient courseClient;

    @Value("${server.port:8083}")
    private int port;

    @Value("${spring.threads.virtual.enabled:false}")
    private boolean virtualThreadsEnabled;

    @GetMapping("/ping")
    public ResponseEntity<Map<String, Object>> ping() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "community-service");
        response.put("status", "UP");
        response.put("port", port);
        response.put("virtualThreadsEnabled", virtualThreadsEnabled);
        response.put("isVirtualThread", Thread.currentThread().isVirtual());

        // 1. Kiểm tra kết nối CSDL PostgreSQL (community_db)
        String dbStatus = "DISCONNECTED";
        try (Connection conn = dataSource.getConnection()) {
            if (conn.isValid(2)) {
                dbStatus = "CONNECTED (" + conn.getMetaData().getDatabaseProductName() + " "
                        + conn.getMetaData().getDatabaseProductVersion() + ")";
            }
        } catch (Exception e) {
            log.error("Database connection check failed", e);
            dbStatus = "ERROR: " + e.getMessage();
        }
        response.put("database", dbStatus);

        // 2. Kiểm tra giao tiếp OpenFeign sang course-service
        Map<String, Object> feignStatus = new LinkedHashMap<>();
        try {
            Map<String, Object> coursePingResult = courseClient.ping();
            feignStatus.put("status", "CONNECTED");
            feignStatus.put("targetService", "course-service");
            feignStatus.put("courseResponse", coursePingResult);
        } catch (Exception e) {
            log.warn("Feign call to course-service failed: {}", e.getMessage());
            feignStatus.put("status", "UNAVAILABLE");
            feignStatus.put("error", e.getMessage());
        }
        response.put("courseServiceFeign", feignStatus);

        response.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(response);
    }
}
