package com.vims.course.service;

import com.vims.course.dto.CourseJoinableResponse;
import com.vims.course.dto.CourseResponse;
import com.vims.course.dto.CourseScheduleDTO;
import com.vims.course.dto.CreateCourseRequest;
import com.vims.course.entity.Course;
import com.vims.course.entity.CourseSchedule;
import com.vims.course.repository.CourseRepository;
import com.vims.notification.event.EnrollmentCreatedEvent;
import com.vims.room.entity.RoomEntity;
import com.vims.room.repository.RoomRepository;
import com.vims.user.entity.User;
import com.vims.user.service.EmailService;
import com.vims.user.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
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
    private final EmailService emailService;
    private final ApplicationEventPublisher eventPublisher;
    private final RoomRepository roomRepository;

    @PersistenceContext
    private EntityManager entityManager;


    @Transactional
    public CourseResponse createCourse(CreateCourseRequest request, Long instructorId) {
        User instructor = userService.findById(instructorId);

        // 코드가 없으면 자동 생성(8자리)
        String code = (request.getCode() == null || request.getCode().isBlank())
                ? emailService.generateRandomCode(8)
                : request.getCode();

        Course course = Course.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .code(code)
                .instructor(instructor)
                .isRecurring(request.isRecurring())
                .build();

        // is_recurring 여부와 상관없이 스케줄 입력이 있으면 저장
        if (request.getSchedules() != null) {
            for (CourseScheduleDTO dto : request.getSchedules()) {
                boolean hasWeekday = request.isRecurring() && dto.getDayOfWeek() != null;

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

                // 단발성 또는 주간 확장 불가 시 단일 스케줄 저장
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

    // 로그인 사용자가 수강 중인 코스 목록
    @Transactional(readOnly = true)
    public List<CourseResponse> findEnrolledCourses(Long userId) {
        List<Course> courses = courseRepository.findDistinctByEnrolledUserId(userId);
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

    // 참여 코드 검증 후 수강생 등록 (코드 검증 필수)
    @Transactional
    public void joinCourseWithCode(Long courseId, String providedCode,Long instructorId, Long userId,String username ) {
        // 코스 존재 확인 및 코드 검증
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 코스입니다."));
        
        String actualCode = course.getCode();
        if (actualCode == null || actualCode.isBlank() || !actualCode.equals(providedCode)) {
            throw new IllegalArgumentException("코스 참여 코드가 일치하지 않습니다.");
        }

        // 중복 확인 (course_id, user_id)
        Number cnt = (Number) entityManager.createNativeQuery(
                        "select count(*) from course_students where course_id = ? and user_id = ?")
                .setParameter(1, courseId)
                .setParameter(2, userId)
                .getSingleResult();
        if (cnt.longValue() > 0) {
            throw new IllegalArgumentException("이미 이 코스에 등록된 사용자입니다.");
        }

        // 수강생 등록
        entityManager.createNativeQuery(
                        "insert into course_students (course_id, user_id, created_at) values (?, ?, now())")
                .setParameter(1, courseId)
                .setParameter(2, userId)
                .executeUpdate();

        //이벤트 발송
        eventPublisher.publishEvent(new EnrollmentCreatedEvent(instructorId,courseId,course.getTitle(),username));


    }

    // 수강신청 삭제 (수강 탈퇴)
    @Transactional
    public void withdrawFromCourse(Long courseId, Long userId) {
        // 코스 존재 확인
        courseRepository.findById(courseId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 코스입니다."));

        // 수강 등록 여부 확인
        Number cnt = (Number) entityManager.createNativeQuery(
                        "select count(*) from course_students where course_id = ? and user_id = ?")
                .setParameter(1, courseId)
                .setParameter(2, userId)
                .getSingleResult();
        if (cnt.longValue() == 0) {
            throw new IllegalArgumentException("해당 코스에 등록되지 않은 사용자입니다.");
        }

        // 수강신청 삭제
        int deletedRows = entityManager.createNativeQuery(
                        "delete from course_students where course_id = ? and user_id = ?")
                .setParameter(1, courseId)
                .setParameter(2, userId)
                .executeUpdate();
        
        if (deletedRows == 0) {
            throw new IllegalStateException("수강신청 삭제에 실패했습니다.");
        }
    }

    // 코스 삭제 (본인이 생성한 코스만 삭제 가능)
    @Transactional
    public void deleteCourse(Long courseId, Long instructorId) {
        // 코스 존재 확인 및 강사 권한 검증
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 코스입니다."));
        
        // 강사 권한 확인 (본인이 생성한 코스만 삭제 가능)
        if (!course.getInstructor().getId().equals(instructorId)) {
            throw new IllegalArgumentException("해당 코스를 삭제할 권한이 없습니다.");
        }
        
        // 코스 삭제 (CASCADE로 인해 course_students, course_schedules도 자동 삭제됨)
        courseRepository.deleteById(courseId);
    }

    // courseId로 해당 코스의 오늘 생성된 방이 조인 가능한지 확인
    public boolean isJoinable(String courseId) {
        try {
            Long courseIdLong = Long.parseLong(courseId);
            
            // courseId와 오늘 날짜로 해당 코스의 방들을 찾기 (최신순 정렬)
            List<RoomEntity> rooms = roomRepository.findTodayRoomsByCourseId(courseIdLong);
            
            // 오늘 생성된 방이 없으면 조인 불가능
            if (rooms.isEmpty()) {
                return false;
            }
            
            // 가장 최신 방(첫 번째)이 닫혀있지 않으면 조인 가능
            RoomEntity latestRoom = rooms.get(0);
            return latestRoom.getIsClosed() == null || !latestRoom.getIsClosed();
            
        } catch (NumberFormatException e) {
            // courseId가 숫자가 아니면 조인 불가능
            return false;
        }
    }

    // courseId로 해당 코스의 오늘 생성된 방 정보와 조인 가능 여부를 함께 반환
    public CourseJoinableResponse getJoinableInfo(String courseId) {
        try {
            Long courseIdLong = Long.parseLong(courseId);

            // courseId와 오늘 날짜로 해당 코스의 방들을 찾기 (최신순 정렬)
            List<RoomEntity> rooms = roomRepository.findTodayRoomsByCourseId(courseIdLong);

            // 오늘 생성된 방이 없으면 조인 불가능
            if (rooms.isEmpty()) {
                return new CourseJoinableResponse(false, null, null);
            }

            // 가장 최신 방(첫 번째)이 닫혀있지 않으면 조인 가능
            RoomEntity latestRoom = rooms.get(0);
            boolean isJoinable = latestRoom.getIsClosed() == null || !latestRoom.getIsClosed();

            return new CourseJoinableResponse(isJoinable, latestRoom.getRoomCode(), latestRoom.getTitle());

        } catch (NumberFormatException e) {
            // courseId가 숫자가 아니면 조인 불가능
            return new CourseJoinableResponse(false, null, null);
        }
    }

    //사용자가 특정 코스의 강사인지 확인
    public boolean isUserInstructorOfCourse(Long userId, Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 코스입니다."));
        return course.getInstructor().getId().equals(userId);
    }

    private CourseResponse convertToResponse(Course course) {
        CourseResponse resp = new CourseResponse();
        resp.setId(course.getId());
        resp.setTitle(course.getTitle());
        resp.setDescription(course.getDescription());
        resp.setCode(course.getCode());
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

    //사용자가 특정 코스에 등록되어 있는지 확인
    public boolean isUserEnrolledInCourse(Long userId, Long courseId) {
        Number cnt = (Number) entityManager.createNativeQuery(
                        "select count(*) from course_students where course_id = ? and user_id = ?")
                .setParameter(1, courseId)
                .setParameter(2, userId)
                .getSingleResult();
        return cnt.longValue() > 0;
    }

    //코스에 등록된 모든 사용자 ID 목록 조회
    public List<Long> getEnrolledUserIds(Long courseId) {
        @SuppressWarnings("unchecked")
        List<Number> userIds = entityManager.createNativeQuery(
                        "select user_id from course_students where course_id = ?")
                .setParameter(1, courseId)
                .getResultList();

        return userIds.stream()
                .map(Number::longValue)
                .toList();
    }
}
