package vn.edu.lms.community.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import vn.edu.lms.community.domain.entity.QaAnswer;
import vn.edu.lms.community.dto.response.AnswerResponse;

import java.util.List;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface QaAnswerMapper {

    @Mapping(target = "id", source = "entity.id")
    @Mapping(target = "threadId", source = "entity.threadId")
    @Mapping(target = "parentId", source = "entity.parentId")
    @Mapping(target = "authorId", source = "entity.authorId")
    @Mapping(target = "authorRole", source = "entity.authorRole")
    @Mapping(target = "isInstructorAnswer", source = "entity.isInstructorAnswer")
    @Mapping(target = "content", source = "entity.content")
    @Mapping(target = "isEdited", source = "entity.isEdited")
    @Mapping(target = "createdAt", source = "entity.createdAt")
    @Mapping(target = "updatedAt", source = "entity.updatedAt")
    @Mapping(target = "replies", source = "replies")
    AnswerResponse toAnswerResponse(QaAnswer entity, List<AnswerResponse> replies);

    default AnswerResponse toAnswerResponse(QaAnswer entity) {
        return toAnswerResponse(entity, List.of());
    }
}
