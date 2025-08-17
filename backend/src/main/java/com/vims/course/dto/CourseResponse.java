package com.vims.course.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class CourseResponse {
    private Long id;
    private String title;
    private String description;
    private String code;
    private Long instructorId;
    private String instructorName;
    private boolean isRecurring; // 정기 강의 여부 (추가!)
    private LocalDateTime createdAt;
    private List<CourseScheduleDTO> schedules; // 스케줄 포함 응답

}
