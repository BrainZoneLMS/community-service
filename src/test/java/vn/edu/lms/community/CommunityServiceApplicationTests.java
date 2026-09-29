package vn.edu.lms.community;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import vn.edu.lms.community.client.CourseClient;

@SpringBootTest
@ActiveProfiles("test")
class CommunityServiceApplicationTests {

    @MockBean
    private CourseClient courseClient;

    @Test
    void contextLoads() {
    }
}
