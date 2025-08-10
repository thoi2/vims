package com.vims.course.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class CreateCourseRequest {
    private String title;
    private String description;
    @JsonProperty("isRecurring")
    private boolean isRecurring; // 정기 강의 여부

    // 정기 스케쥴 저장위함
    private List<CourseScheduleDTO> schedules;
}
