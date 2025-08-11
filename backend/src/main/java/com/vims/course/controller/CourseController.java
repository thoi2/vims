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
    
    
    // 참여 코드 검증 + 수강생 등록(로그인 사용자만)
    @PostMapping("/student/join")
    public ResponseEntity<?> joinStudent(@AuthenticationPrincipal User user,
    @RequestBody CourseStudentRequest request){
        if (request.getCourseId() == null || request.getCode() == null || request.getCode().isBlank()) {
            return ResponseEntity.badRequest().body("courseId와 code는 필수입니다.");
        }
        courseService.joinCourseWithCode(request.getCourseId(), request.getCode(), user.getId());
        return ResponseEntity.ok().build();
    }
    // 내가 수강 중인 코스 목록
    @GetMapping("/me/enrolled")
    public ResponseEntity<List<CourseResponse>> getMyEnrolledCourses(@AuthenticationPrincipal User user) {
        List<CourseResponse> responses = courseService.findEnrolledCourses(user.getId());
        return ResponseEntity.ok(responses);
    }
    
    
}
