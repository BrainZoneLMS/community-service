package vn.edu.lms.community.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import vn.edu.lms.community.domain.entity.CourseReview;
import vn.edu.lms.community.dto.response.CreateReviewResponse;

/**
 * MapStruct mapper for converting CourseReview entities to response DTOs.
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface CourseReviewMapper {
    CreateReviewResponse toCreateReviewResponse(CourseReview entity);
}
