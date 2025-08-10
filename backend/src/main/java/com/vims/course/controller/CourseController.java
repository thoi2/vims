package com.vims.course.controller;

import com.vims.course.dto.CreateCourseRequest;
import com.vims.course.dto.CourseResponse;
import com.vims.course.dto.CourseStudentRequest;
import com.vims.course.service.CourseService;
import com.vims.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.util.List;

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


    @GetMapping("/me")
    public ResponseEntity<List<CourseResponse>> getMyCourses(@AuthenticationPrincipal User user) {
        java.util.List<CourseResponse> responses = courseService.findMyCourses(user.getId());
        return ResponseEntity.ok(responses);
    }

    // 사용자명(keyword)으로 코스 검색
    @GetMapping("/search/by-username")
    public ResponseEntity<List<CourseResponse>> searchByUsername(@RequestParam("q") String keyword) {
        List<CourseResponse> responses = courseService.searchCoursesByInstructorName(keyword);
        return ResponseEntity.ok(responses);
    }

    // 시작일(LocalDate 기준)로 코스 검색
    @GetMapping("/search/by-start-date")
    public ResponseEntity<List<CourseResponse>> searchByStartDate(@RequestParam("date") LocalDate date) {
        List<CourseResponse> responses = courseService.searchCoursesByStartDate(date);
        return ResponseEntity.ok(responses);
    }


    // 수강생 등록(로그인 사용자/비로그인 모두 지원)
    @PostMapping("/students")
    public ResponseEntity<Void> addStudent(@AuthenticationPrincipal User user,
                                           @RequestBody CourseStudentRequest request) {
        if (request.getCourseId() == null) {
            return ResponseEntity.badRequest().build();
        }
        // 로그인 사용자만 지원: 인증 사용자에서 email/userId 사용, 이름은 요청에 있으면 우선 사용
        Long userId = user.getId();
        String email = user.getEmail();
        String name = (request.getName() != null && !request.getName().trim().isEmpty()) ? request.getName() : user.getUsername();
        courseService.addStudentToCourse(request.getCourseId(), email, name, userId);
        return ResponseEntity.ok().build();
    }


}
