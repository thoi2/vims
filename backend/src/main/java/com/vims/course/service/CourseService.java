package com.vims.course.service;

import com.vims.course.dto.CourseResponse;
import com.vims.course.dto.CourseScheduleDTO;
import com.vims.course.dto.CreateCourseRequest;
import com.vims.course.entity.Course;
import com.vims.course.entity.CourseSchedule;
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


    @Transactional
    public CourseResponse createCourse(CreateCourseRequest request, Long instructorId) {
        User instructor = userService.findById(instructorId);

        Course course = Course.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .instructor(instructor)
                .isRecurring(request.isRecurring())
                .build();

        if (request.isRecurring() && request.getSchedules() != null) {
            for (CourseScheduleDTO dto : request.getSchedules()) {
                CourseSchedule schedule = CourseSchedule.builder()
                        .startDatetime(dto.getStartDatetime())
                        .endDatetime(dto.getEndDatetime())
                        .dayOfWeek(dto.getDayOfWeek())
                        .startTime(dto.getStartTime())
                        .endTime(dto.getEndTime())
                        .recurrenceEndDate(dto.getRecurrenceEndDate())
                        .build();

                // 🚀 연관관계 세팅
                course.addSchedule(schedule);
            }
        }

        Course savedCourse = courseRepository.save(course);
        return convertToResponse(savedCourse);
    }





    private CourseResponse convertToResponse(Course course) {
        CourseResponse resp = new CourseResponse();
        resp.setId(course.getId());
        resp.setTitle(course.getTitle());
        resp.setDescription(course.getDescription());
        resp.setRecurring(course.isRecurring());
        if (course.getInstructor() != null) {
            resp.setInstructorId(course.getInstructor().getId());
            resp.setInstructorName(course.getInstructor().getUsername());
        }
        resp.setCreatedAt(course.getCreatedAt());
        return resp;
    }

}
