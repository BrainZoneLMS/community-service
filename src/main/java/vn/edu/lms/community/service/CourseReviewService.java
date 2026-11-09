package vn.edu.lms.community.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import vn.edu.lms.community.domain.entity.CourseReview;
import vn.edu.lms.community.dto.request.CreateReviewRequest;
import vn.edu.lms.community.dto.response.CreateReviewResponse;
import vn.edu.lms.community.mapper.CourseReviewMapper;
import vn.edu.lms.community.repository.CourseReviewRepository;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseReviewService {

    CourseReviewRepository courseReviewRepository;
    CourseReviewMapper courseReviewMapper;

    @Transactional
    public CreateReviewResponse createReview(UUID courseId, UUID studentId, CreateReviewRequest request) {
        CourseReview courseReview = CourseReview.builder()
                .courseId(courseId)
                .studentId(studentId)
                .rating(request.rating())
                .comment(request.comment())
                .isEdited(false)
                .isDeleted(false)
                .build();

        CourseReview savedReview = courseReviewRepository.save(courseReview);
        return courseReviewMapper.toCreateReviewResponse(savedReview);
    }
}
