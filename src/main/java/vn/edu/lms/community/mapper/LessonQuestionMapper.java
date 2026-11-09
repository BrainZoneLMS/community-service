package vn.edu.lms.community.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import vn.edu.lms.community.domain.entity.LessonQuestion;
import vn.edu.lms.community.dto.response.AnswerResponse;
import vn.edu.lms.community.dto.response.QuestionDetailResponse;
import vn.edu.lms.community.dto.response.QuestionSummaryResponse;

import java.util.List;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface LessonQuestionMapper {

    @Mapping(target = "answersCount", source = "answersCount")
    QuestionSummaryResponse toSummaryResponse(LessonQuestion entity, Integer answersCount);

    @Mapping(target = "id", source = "entity.id")
    @Mapping(target = "courseId", source = "entity.courseId")
    @Mapping(target = "lessonId", source = "entity.lessonId")
    @Mapping(target = "studentId", source = "entity.studentId")
    @Mapping(target = "title", source = "entity.title")
    @Mapping(target = "content", source = "entity.content")
    @Mapping(target = "videoTimestampSeconds", source = "entity.videoTimestampSeconds")
    @Mapping(target = "isPinned", source = "entity.isPinned")
    @Mapping(target = "isResolved", source = "entity.isResolved")
    @Mapping(target = "isEdited", source = "entity.isEdited")
    @Mapping(target = "createdAt", source = "entity.createdAt")
    @Mapping(target = "updatedAt", source = "entity.updatedAt")
    @Mapping(target = "answersCount", source = "answersCount")
    @Mapping(target = "answers", source = "answers")
    QuestionDetailResponse toDetailResponse(LessonQuestion entity, Integer answersCount, List<AnswerResponse> answers);
}
