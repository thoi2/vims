package com.vims.course.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@NoArgsConstructor
public class CourseScheduleDTO {
    private LocalDateTime startDatetime;
    private LocalDateTime endDatetime;
    private Integer dayOfWeek;       // 0 ~ 6
    private LocalTime startTime;
    private LocalTime endTime;
    private LocalDate recurrenceEndDate;
}
