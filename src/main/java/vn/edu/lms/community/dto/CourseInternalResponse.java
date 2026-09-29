package vn.edu.lms.community.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseInternalResponse {
    private UUID courseId;
    private UUID instructorId;
    private UUID categoryId;
    private String title;
    private String slug;
    private BigDecimal price;
    private Boolean isFree;
    private String level;
    private String learningMode;
    private String status;
    private Integer totalChapters;
    private Integer totalLessons;
    private Integer totalDurationSeconds;
    private BigDecimal ratingAvg;
    private Integer enrolledCount;
}
