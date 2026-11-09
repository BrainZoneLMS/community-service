package vn.edu.lms.community.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import vn.edu.lms.community.domain.entity.CourseReview;
import vn.edu.lms.community.dto.response.CourseReviewResponse;
import vn.edu.lms.community.dto.response.CreateReviewResponse;

import java.util.List;

/**
 * MapStruct mapper for converting CourseReview entities to response DTOs.
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface CourseReviewMapper {
    CreateReviewResponse toCreateReviewResponse(CourseReview entity);
    CourseReviewResponse toCourseReviewResponse(CourseReview entity);
    List<CourseReviewResponse> toCourseReviewResponseList(List<CourseReview> entities);
}

