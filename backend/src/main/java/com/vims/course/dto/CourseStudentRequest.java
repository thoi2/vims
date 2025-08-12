package com.vims.course.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class CourseStudentRequest {
    private Long courseId;
    private String code; // 코스 참여 코드(필수)
    private Long instructorId; // 강사 ID

}


