package com.vims.course.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CourseJoinableResponse {
    private boolean joinable;
    private String roomCode;
    private String roomTitle;
}
