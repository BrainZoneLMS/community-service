package vn.edu.lms.community;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.BufferedReader;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

@SpringBootApplication
@EnableScheduling
@EnableFeignClients
@EnableJpaRepositories(basePackages = "vn.edu.lms.community.repository")
public class CommunityServiceApplication {

    public static void main(String[] args) {
        loadDotEnvIfPresent();
        SpringApplication.run(CommunityServiceApplication.class, args);
    }

    /**
     * Tự động nạp các biến từ tệp .env tại thư mục gốc vào System Properties nếu chưa có.
     * Giúp ứng dụng chạy liền mạch khi ấn Run trong VS Code, IntelliJ hoặc lệnh mvn spring-boot:run.
     */
    private static void loadDotEnvIfPresent() {
        File envFile = new File(".env");
        if (!envFile.exists() || !envFile.isFile()) {
            return;
        }

        try (BufferedReader reader = Files.newBufferedReader(envFile.toPath(), StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#") || !line.contains("=")) {
                    continue;
                }
                int eqIdx = line.indexOf('=');
                String key = line.substring(0, eqIdx).trim();
                String value = line.substring(eqIdx + 1).trim();

                if ((value.startsWith("\"") && value.endsWith("\"")) || (value.startsWith("'") && value.endsWith("'"))) {
                    value = value.substring(1, value.length() - 1);
                }

                if (System.getProperty(key) == null && System.getenv(key) == null) {
                    System.setProperty(key, value);
                }
            }
        } catch (Exception ignored) {
            // Bỏ qua lỗi nếu không đọc được .env để Spring Boot fallback về application.yml
        }
    }
}
