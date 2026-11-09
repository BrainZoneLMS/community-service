package vn.edu.lms.community.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import vn.edu.lms.community.domain.entity.Announcement;
import vn.edu.lms.community.dto.response.AnnouncementResponse;

/**
 * MapStruct mapper for converting Announcement entities to response DTOs.
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AnnouncementMapper {
    AnnouncementResponse toAnnouncementResponse(Announcement entity);
}
