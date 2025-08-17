package com.vims.course.controller;

import com.vims.course.dto.CourseJoinableResponse;
import com.vims.course.dto.CreateCourseRequest;
import com.vims.course.dto.CourseResponse;
import com.vims.course.dto.CourseStudentRequest;
import com.vims.course.service.CourseService;
import com.vims.notification.repository.EmitterRepository;
import com.vims.notification.service.NotificationService;
import com.vims.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RequestMapping("/api/course")
@RestController
@Slf4j
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;
    private final NotificationService notificationService;
    private final EmitterRepository emitterRepository;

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
        log.info("수강생 등록 요청 - userId: {}, courseId: {}, code: {}, instructorId: {}", 
                 user.getId(), request.getCourseId(), request.getCode(), request.getInstructorId());
        
        if (request.getCourseId() == null || request.getCode() == null || request.getCode().isBlank()) {
            return ResponseEntity.badRequest().body("courseId와 code는 필수입니다.");
        }
        
        if (request.getInstructorId() == null) {
            return ResponseEntity.badRequest().body("instructorId는 필수입니다.");
        }
        
        try {
            //알람 발송을 위해 instructorid 도 함께 전달
            courseService.joinCourseWithCode(request.getCourseId(), request.getCode(), request.getInstructorId(),user.getId(),user.getUsername());
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            String message = e.getMessage();
            if (message.contains("존재하지 않는 코스") || message.contains("참여 코드가 일치하지 않습니다")) {
                return ResponseEntity.status(400).body("참여코드가 올바르지 않습니다.");
            } else if (message.contains("이미 이 코스에 등록된 사용자")) {
                return ResponseEntity.status(409).body("이미 참여한 강의입니다.");
            } else {
                return ResponseEntity.status(500).body(message);
            }
        }
    }
    // 내가 수강 중인 코스 목록
    @GetMapping("/me/enrolled")
    public ResponseEntity<List<CourseResponse>> getMyEnrolledCourses(@AuthenticationPrincipal User user) {
        List<CourseResponse> responses = courseService.findEnrolledCourses(user.getId());
        return ResponseEntity.ok(responses);
    }

    //미팅카드에서 조인 가능한 방 확인 (roomCode 포함)
    @GetMapping("/joinable/{courseId}")
    public ResponseEntity<CourseJoinableResponse> isJoinableCourse(@PathVariable("courseId") String courseId) {
        CourseJoinableResponse response = courseService.getJoinableInfo(courseId);
        System.out.println("Joinable: " + response.isJoinable() + ", RoomCode: " + response.getRoomCode());
        return ResponseEntity.ok(response);
    }
    // 수강신청 삭제 (수강 탈퇴)
    @DeleteMapping("/student/withdraw/{courseId}")
    public ResponseEntity<?> withdrawFromCourse(@AuthenticationPrincipal User user,
                                               @PathVariable Long courseId) {
        try {
            courseService.withdrawFromCourse(courseId, user.getId());
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            String message = e.getMessage();
            if (message.contains("존재하지 않는 코스")) {
                return ResponseEntity.status(404).body("존재하지 않는 코스입니다.");
            } else if (message.contains("등록되지 않은 사용자")) {
                return ResponseEntity.status(400).body("해당 코스에 등록되지 않은 사용자입니다.");
            } else {
                return ResponseEntity.status(400).body(message);
            }
        } catch (IllegalStateException e) {
            return ResponseEntity.status(500).body("수강신청 삭제에 실패했습니다.");
        }
    }
    
    // 코스 삭제 (본인이 생성한 코스만 삭제 가능)
    @DeleteMapping("/delete/{courseId}")
    public ResponseEntity<?> deleteCourse(@AuthenticationPrincipal User user,
                                         @PathVariable Long courseId) {
        try {
            courseService.deleteCourse(courseId, user.getId());
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            String message = e.getMessage();
            if (message.contains("존재하지 않는 코스")) {
                return ResponseEntity.status(404).body("존재하지 않는 코스입니다.");
            } else if (message.contains("삭제할 권한이 없습니다")) {
                return ResponseEntity.status(403).body("해당 코스를 삭제할 권한이 없습니다.");
            } else {
                return ResponseEntity.status(400).body(message);
            }
        } catch (Exception e) {
            return ResponseEntity.status(500).body("코스 삭제에 실패했습니다.");
        }
    }

    //join 활성화를 위한 알림 채널
    @GetMapping(value = "/{courseId}/room-status", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribeToCourseRoomStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Long courseId,
            @RequestHeader(value = "Last-Event-ID", required = false) String lastEventId
    ) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        // 사용자가 해당 코스에 등록되어 있는지 확인
        boolean isEnrolled = courseService.isUserEnrolledInCourse(user.getId(), courseId);
        if (!isEnrolled) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "해당 코스에 등록되지 않은 사용자입니다.");
        }

        long lastId = 0L;
        if (lastEventId != null && !lastEventId.isBlank()) {
            try {
                lastId = Long.parseLong(lastEventId);
            } catch (NumberFormatException ignored) {}
        }

        // Emitter 생성
        SseEmitter emitter = emitterRepository.add(user.getId());

        try {
            // 초기 연결 확인
            emitter.send(SseEmitter.event()
                    .name("ping")
                    .comment("connected to course room status")
                    .data("ok"));

            log.info("Course room status monitoring started: courseId={}, userId={}", courseId, user.getId());

        } catch (Exception e) {
            emitter.completeWithError(e);
            return emitter;
        }

        return emitter;
    }

    /**
     * 코스별 방 상태 알림을 수동으로 발송하는 API (테스트용)
     */
    @PostMapping("/{courseId}/notify-room-status")
    public ResponseEntity<?> notifyRoomStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Long courseId,
            @RequestParam String status, // "created" 또는 "ended"
            @RequestParam String roomTitle,
            @RequestParam String roomCode
    ) {
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        // 사용자가 해당 코스의 강사인지 확인
        boolean isInstructor = courseService.isUserInstructorOfCourse(user.getId(), courseId);
        if (!isInstructor) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("해당 코스의 강사가 아닙니다.");
        }

        try {
            Map<String, Object> payload = Map.of(
                    "courseId", courseId,
                    "roomTitle", roomTitle,
                    "roomCode", roomCode
            );

            // 방 생성 알림만 지원 (방 종료 알림은 제거됨)
            if (!status.equals("created")) {
                return ResponseEntity.badRequest().body("방 종료 알림은 지원하지 않습니다.");
            }

            String message = "선택하신 코스의 " + roomTitle + " 수업이 시작되었습니다.";

            // 코스에 등록된 모든 사용자에게 알림 발송
            List<Long> enrolledUsers = courseService.getEnrolledUserIds(courseId);
            for (Long userId : enrolledUsers) {
                notificationService.createAndPush(userId,
                        com.vims.notification.entity.NotificationType.CREATE_ROOM, message, payload);
            }

            return ResponseEntity.ok().body("알림이 발송되었습니다.");

        } catch (Exception e) {
            log.error("방 상태 알림 발송 실패", e);
            return ResponseEntity.internalServerError().body("알림 발송에 실패했습니다.");
        }
    }
    
}
