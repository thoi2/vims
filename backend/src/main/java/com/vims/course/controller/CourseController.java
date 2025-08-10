package com.vims.course.controller;

import com.vims.course.dto.CreateCourseRequest;
import com.vims.course.dto.CourseResponse;
import com.vims.course.service.CourseService;
import com.vims.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RequestMapping("/api/course")
@RestController
@Slf4j
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;

    /**
     * 코스 생성
     */
    @PostMapping("/create")
    public ResponseEntity<CourseResponse> createCourse(
            @AuthenticationPrincipal User user,
            @RequestBody CreateCourseRequest request) {

        if (request.getTitle() == null || request.getTitle().trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        CourseResponse response = courseService.createCourse(request, user.getId());
        return ResponseEntity.ok(response);
    }






}
