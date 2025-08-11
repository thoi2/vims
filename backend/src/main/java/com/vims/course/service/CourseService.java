package com.vims.course.service;

import com.vims.course.dto.CourseResponse;
import com.vims.course.entity.Course;
import com.vims.course.repository.CourseRepository;
import com.vims.user.entity.User;
import com.vims.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class CourseService {
    
    private final CourseRepository courseRepository;
    private final UserService userService;

    /**
     * 코스 생성
     */
    @Transactional
    public CourseResponse createCourse(String title, String description, Long instructorId) {
        // 강사 정보 조회
        User instructor = userService.findById(instructorId);
        
        // 코스 생성 (Lombok Builder 사용)
        Course course = Course.builder()
                .title(title)
                .description(description)
                .instructor(instructor)
                .build();
        Course savedCourse = courseRepository.save(course);
        
        log.info("코스 생성 완료: courseId={}, title={}, instructorId={}", 
                savedCourse.getId(), title, instructorId);
        
        return convertToResponse(savedCourse);
    }

    private CourseResponse convertToResponse(Course course) {
        CourseResponse resp = new CourseResponse();
        resp.setId(course.getId());
        resp.setTitle(course.getTitle());
        resp.setDescription(course.getDescription());
        if (course.getInstructor() != null) {
            resp.setInstructorId(course.getInstructor().getId());
            resp.setInstructorName(course.getInstructor().getUsername());
        }
        resp.setCreatedAt(course.getCreatedAt());
        return resp;
    }
}
