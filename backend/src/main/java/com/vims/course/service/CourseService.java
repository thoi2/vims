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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class CourseService {
    
    private final CourseRepository courseRepository;
    private final UserService userService;
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;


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
                boolean hasWeekday = dto.getDayOfWeek() != null;

                if (hasWeekday) {
                    LocalDate startDate = dto.getStartDatetime() != null
                            ? dto.getStartDatetime().toLocalDate()
                            : null;
                    LocalDate endDate = dto.getRecurrenceEndDate() != null
                            ? dto.getRecurrenceEndDate()
                            : (dto.getEndDatetime() != null ? dto.getEndDatetime().toLocalDate() : null);

                    LocalTime startTime = dto.getStartTime() != null
                            ? dto.getStartTime()
                            : (dto.getStartDatetime() != null ? dto.getStartDatetime().toLocalTime() : null);
                    LocalTime endTime = dto.getEndTime() != null
                            ? dto.getEndTime()
                            : (dto.getEndDatetime() != null ? dto.getEndDatetime().toLocalTime() : null);

                    if (startDate != null && endDate != null && startTime != null && endTime != null) {
                        int targetDow = dto.getDayOfWeek() % 7; // 0~6, 일요일=0
                        for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
                            int dowMod7 = d.getDayOfWeek().getValue() % 7; // 월=1..일=7 → 0..6 매핑
                            if (dowMod7 == targetDow) {
                                LocalDateTime occStart = LocalDateTime.of(d, startTime);
                                LocalDateTime occEnd = LocalDateTime.of(d, endTime);
                                CourseSchedule expanded = CourseSchedule.builder()
                                        .startDatetime(occStart)
                                        .endDatetime(occEnd)
                                        .dayOfWeek(dto.getDayOfWeek())
                                        .startTime(startTime)
                                        .endTime(endTime)
                                        .recurrenceEndDate(dto.getRecurrenceEndDate())
                                        .build();
                                course.addSchedule(expanded);
                            }
                        }
                        continue; // 이 DTO는 확장 완료
                    }
                }

                // 주간 확장 불가 시 단일 스케줄 저장
                CourseSchedule schedule = CourseSchedule.builder()
                        .startDatetime(dto.getStartDatetime())
                        .endDatetime(dto.getEndDatetime())
                        .dayOfWeek(dto.getDayOfWeek())
                        .startTime(dto.getStartTime())
                        .endTime(dto.getEndTime())
                        .recurrenceEndDate(dto.getRecurrenceEndDate())
                        .build();
                course.addSchedule(schedule);
            }
        }

        Course savedCourse = courseRepository.save(course);
        return convertToResponse(savedCourse);
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> findMyCourses(Long instructorId) {
        List<Course> courses = courseRepository.findByInstructor_IdOrderByCreatedAtDesc(instructorId);
        List<CourseResponse> responses = new ArrayList<>();
        for (Course c : courses) {
            responses.add(convertToResponse(c));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> searchCoursesByInstructorName(String usernameKeyword) {
        List<Course> courses = courseRepository
                .findDistinctByInstructor_UsernameContainingIgnoreCaseOrderByCreatedAtDesc(usernameKeyword);
        List<CourseResponse> responses = new ArrayList<>();
        for (Course c : courses) {
            responses.add(convertToResponse(c));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> searchCoursesByStartDate(LocalDate date) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.plusDays(1).atStartOfDay();
        List<Course> courses = courseRepository.findDistinctByScheduleStartBetween(start, end);
        // 정렬은 서비스 계층에서: 해당 코스의 스케줄 중 요청일 범위에 속하는 가장 이른 시작시간 기준
        courses.sort((a, b) -> {
            LocalDateTime aMin = a.getSchedules().stream()
                    .map(CourseSchedule::getStartDatetime)
                    .filter(dt -> !dt.isBefore(start) && dt.isBefore(end))
                    .min(LocalDateTime::compareTo)
                    .orElse(LocalDateTime.MAX);
            LocalDateTime bMin = b.getSchedules().stream()
                    .map(CourseSchedule::getStartDatetime)
                    .filter(dt -> !dt.isBefore(start) && dt.isBefore(end))
                    .min(LocalDateTime::compareTo)
                    .orElse(LocalDateTime.MAX);
            return aMin.compareTo(bMin);
        });
        List<CourseResponse> responses = new ArrayList<>();
        for (Course c : courses) {
            responses.add(convertToResponse(c));
        }
        return responses;
    }

    // 수강생 등록: 코스별 이메일 중복 방지(unique)
    @Transactional
    public void addStudentToCourse(Long courseId, String email, String name, Long userId) {
        // 코스 존재 확인 (FK 제약 전 사전 검증)
        courseRepository.findById(courseId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 코스입니다."));

        // 중복 확인
        Number cnt = (Number) entityManager.createNativeQuery(
                        "select count(*) from course_students where course_id = ? and email = ?")
                .setParameter(1, courseId)
                .setParameter(2, email)
                .getSingleResult();
        if (cnt.longValue() > 0) {
            throw new IllegalArgumentException("이미 이 코스에 등록된 이메일입니다.");
        }

        // 삽입 (userId는 nullable)
        entityManager.createNativeQuery(
                        "insert into course_students (course_id, email, name, user_id, created_at) values (?, ?, ?, ?, now())")
                .setParameter(1, courseId)
                .setParameter(2, email)
                .setParameter(3, name)
                .setParameter(4, userId)
                .executeUpdate();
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
        if (course.getSchedules() != null && !course.getSchedules().isEmpty()) {
            java.util.List<CourseScheduleDTO> scheduleDTOs = new java.util.ArrayList<>();
            for (com.vims.course.entity.CourseSchedule s : course.getSchedules()) {
                CourseScheduleDTO dto = new CourseScheduleDTO();
                dto.setStartDatetime(s.getStartDatetime());
                dto.setEndDatetime(s.getEndDatetime());
                dto.setDayOfWeek(s.getDayOfWeek());
                dto.setStartTime(s.getStartTime());
                dto.setEndTime(s.getEndTime());
                dto.setRecurrenceEndDate(s.getRecurrenceEndDate());
                scheduleDTOs.add(dto);
            }
            resp.setSchedules(scheduleDTOs);
        }
        return resp;
    }

}
