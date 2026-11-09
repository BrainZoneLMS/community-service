package vn.edu.lms.community.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.edu.lms.community.domain.entity.CourseReview;
import vn.edu.lms.community.dto.request.CreateReviewRequest;
import vn.edu.lms.community.dto.response.CreateReviewResponse;
import vn.edu.lms.community.mapper.CourseReviewMapper;
import vn.edu.lms.community.repository.CourseReviewRepository;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseReviewServiceTest {

    @Mock
    private CourseReviewRepository courseReviewRepository;

    @Mock
    private CourseReviewMapper courseReviewMapper;

    @InjectMocks
    private CourseReviewService courseReviewService;

    @Test
    @DisplayName("createReview should save review entity and map to response DTO")
    void testCreateReview() {
        UUID courseId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();

        CreateReviewRequest request = new CreateReviewRequest((short) 5, "Khóa học tuyệt vời!");

        CourseReview savedEntity = CourseReview.builder()
                .id(reviewId)
                .courseId(courseId)
                .studentId(studentId)
                .rating((short) 5)
                .comment("Khóa học tuyệt vời!")
                .isEdited(false)
                .isDeleted(false)
                .createdAt(OffsetDateTime.now())
                .build();

        CreateReviewResponse expectedResponse = new CreateReviewResponse(
                reviewId, courseId, studentId, (short) 5, "Khóa học tuyệt vời!", false, savedEntity.getCreatedAt()
        );

        when(courseReviewRepository.save(any(CourseReview.class))).thenReturn(savedEntity);
        when(courseReviewMapper.toCreateReviewResponse(savedEntity)).thenReturn(expectedResponse);

        CreateReviewResponse response = courseReviewService.createReview(courseId, studentId, request);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo(reviewId);
        assertThat(response.rating()).isEqualTo((short) 5);
        assertThat(response.comment()).isEqualTo("Khóa học tuyệt vời!");

        verify(courseReviewRepository).save(any(CourseReview.class));
        verify(courseReviewMapper).toCreateReviewResponse(savedEntity);
    }
}
