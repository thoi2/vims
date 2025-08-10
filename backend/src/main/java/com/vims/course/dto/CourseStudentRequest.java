package com.vims.course.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class CourseStudentRequest {
    private Long courseId;
    private String name;
}


