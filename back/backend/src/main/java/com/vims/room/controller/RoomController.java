package com.vims.room.controller;

import com.vims.room.dto.*;
import com.vims.room.entity.RoomEntity;
import com.vims.room.service.LiveKitService;
import com.vims.room.service.RoomService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
@Slf4j
public class RoomController {

    private final RoomService roomService;
    private final LiveKitService liveKitService;

    // ========== 기존 API들 (생략) ==========

    @PostMapping("/create")
    public ResponseEntity<?> createRoom(@RequestBody CreateRoomRequest request) {
        try {
            log.info("Creating room: {}", request.getTitle());
            CreateRoomResponse response = roomService.createRoom(request);

            // 2) ★ Host를 participants 에 즉시 추가
            roomService.addHostAsParticipant(
                    response.getId(),                       // 생성된 roomId
                    request.getHostUserId()             // hostUserId
            );

            String token = liveKitService.createHostToken(
                    response.getRoomCode(),
                    request.getParticipantName(),
                    request.getHostUserId()
            );

            Map<String, Object> result = new HashMap<>();
            result.put("room", response);
            result.put("token", token);

            log.info("Room created successfully: {} with code: {}", response.getTitle(), response.getRoomCode());
            return ResponseEntity.ok(result);

        } catch (IllegalArgumentException e) {
            log.warn("회의실 생성 실패 - 잘못된 요청: {}", e.getMessage());
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            log.error("회의실 생성 실패", e);
            return ResponseEntity.internalServerError().body(new ErrorResponse("회의실 생성에 실패했습니다"));
        }
    }

    @PostMapping("/join")
    public ResponseEntity<?> joinRoom(@Valid @RequestBody RoomJoinRequestDto request) {
        try {
            log.info("회의실 참여 요청. roomCode: {}, participantName: {}, userId: {}",
                request.getRoomCode(), request.getParticipantName(), request.getUserId());

            RoomJoinResponseDto response = roomService.joinRoom(request);
            String token = liveKitService.createGuestToken(
                    request.getRoomCode(),
                    response.getParticipantName(),
                    response.getParticipantId()
            );

            Map<String, Object> result = new HashMap<>();
            result.put("token", token);

            log.info("회의실 참여 성공. 토큰 발급 완료");
            return ResponseEntity.ok(result);

        } catch (IllegalArgumentException e) {
            log.warn("회의실 참여 실패 - 잘못된 요청: {}", e.getMessage());
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            log.error("회의실 참여 실패", e);
            return ResponseEntity.internalServerError().body(new ErrorResponse("회의실 참여에 실패했습니다"));
        }
    }

    @GetMapping("/{roomCode}")
    public ResponseEntity<RoomEntity> getRoomByCode(@PathVariable String roomCode) {
        log.info("Getting room info for code: {}", roomCode);
        Optional<RoomEntity> room = roomService.findByRoomCode(roomCode);

        if (room.isPresent()) {
            return ResponseEntity.ok(room.get());
        } else {
            log.warn("Room not found for code: {}", roomCode);
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/open")
    public ResponseEntity<List<RoomEntity>> getOpenRooms() {
        log.info("Getting all open rooms");
        List<RoomEntity> openRooms = roomService.getOpenRooms();
        return ResponseEntity.ok(openRooms);
    }

    @GetMapping("/user/{hostUserId}")
    public ResponseEntity<List<RoomEntity>> getUserRooms(@PathVariable Long hostUserId) {
        log.info("Getting rooms for user: {}", hostUserId);
        List<RoomEntity> userRooms = roomService.getUserRooms(hostUserId);
        return ResponseEntity.ok(userRooms);
    }

    @GetMapping("/search")
    public ResponseEntity<List<RoomEntity>> searchRooms(@RequestParam String keyword) {
        log.info("Searching rooms with keyword: {}", keyword);
        List<RoomEntity> searchResults = roomService.searchRooms(keyword);
        return ResponseEntity.ok(searchResults);
    }

    @GetMapping("/info/{roomCode}")
    public ResponseEntity<?> getRoomInfo(@PathVariable String roomCode) {
        try {
            log.info("회의실 정보 조회 요청. roomCode: {}", roomCode);
            Optional<RoomInfoDto> roomInfo = roomService.getRoomInfoDto(roomCode);

            if (roomInfo.isPresent()) {
                return ResponseEntity.ok(roomInfo.get());
            } else {
                return ResponseEntity.notFound().build();
            }

        } catch (Exception e) {
            log.error("회의실 정보 조회 실패. roomCode: {}", roomCode, e);
            return ResponseEntity.internalServerError().body(new ErrorResponse("회의실 정보 조회에 실패했습니다"));
        }
    }

    @PostMapping("/leave")
    public ResponseEntity<?> leaveRoom(@Valid @RequestBody RoomLeaveRequestDto request) {
        try {
            log.info("회의실 나가기 요청. roomCode: {}, participantName: {}",
                    request.getRoomCode(), request.getParticipantName());

            LeaveRoomResponse response = roomService.leaveRoom(request);

            log.info("회의실 나가기 처리 완료. roomCode: {}, participantName: {}",
                    request.getRoomCode(), request.getParticipantName());

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            log.warn("회의실 나가기 실패 - 잘못된 요청: {}", e.getMessage());
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            log.error("회의실 나가기 처리 실패. request: {}", request, e);
            return ResponseEntity.internalServerError().body(new ErrorResponse("나가기 처리에 실패했습니다"));
        }
    }

    // ========== 🆕 통합 참가자 제어 API ==========

    /**
     * 참가자 통합 제어 (음소거, 비디오, 화면공유 등)
     */
    @PostMapping("/control")
    public ResponseEntity<?> controlParticipant(@RequestBody ParticipantControlRequestDto request, Authentication authentication) {
        try {
            Long userId = extractUserIdFromAuthentication(authentication);
            if (userId == null || !isHostOfRoom(userId, request.getRoomCode())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new ErrorResponse("호스트만 참가자를 제어할 수 있습니다"));
            }

            log.info("참가자 통합 제어 요청. roomCode: {}, controlType: {}, enable: {}, participants: {}",
                    request.getRoomCode(), request.getControlType(), request.isEnable(), request.getParticipantNames());

            // 제어 타입에 따라 적절한 서비스 메서드 호출
            switch (request.getControlType()) {
                case "mute_audio":
                    if (request.isEnable()) {
                        liveKitService.unmuteAudio(request.getRoomCode(), request.getParticipantNames(), request.getTrackSids());
                    } else {
                        liveKitService.muteAudio(request.getRoomCode(), request.getParticipantNames(), request.getTrackSids());
                    }
                    break;
                    
                case "mute_video":
                    if (request.isEnable()) {
                        liveKitService.unmuteVideo(request.getRoomCode(), request.getParticipantNames(), request.getTrackSids());
                    } else {
                        liveKitService.muteVideo(request.getRoomCode(), request.getParticipantNames(), request.getTrackSids());
                    }
                    break;
                    
                case "stop_screen_share":
                    liveKitService.muteScreenShare(request.getRoomCode(), request.getParticipantNames(), request.getTrackSids());
                    break;
                    
                case "kick_participant": // 🆕 내쫓기 기능 추가
                    String participantName = request.getParticipantNames() != null && !request.getParticipantNames().isEmpty()
                            ? request.getParticipantNames().get(0) : "";
                    String participantIdentity = participantName;
                    liveKitService.kickOut(request.getRoomCode(), participantName, participantIdentity);
                    break;
                    
                default:
                    return ResponseEntity.badRequest()
                            .body(new ErrorResponse("지원하지 않는 제어 타입입니다: " + request.getControlType()));
            }

            String action = request.isEnable() ? "활성화" : "비활성화";
            String message = String.format("참가자 %s 제어가 완료되었습니다", action);
            
            return ResponseEntity.ok(new SimpleResponse(true, message));

        } catch (Exception e) {
            log.error("참가자 통합 제어 실패: roomCode={}, controlType={}, participants={}",
                    request.getRoomCode(), request.getControlType(), request.getParticipantNames(), e);
            return ResponseEntity.internalServerError()
                    .body(new ErrorResponse("참가자 제어에 실패했습니다: " + e.getMessage()));
        }
    }

    // ========== 🗑️ 제거된 개별 API들 ==========
    // 기존의 /mute/audio, /mute/video, /mute/screen, /mute/all
    // /unmute/audio, /unmute/video, /unmute/screen, /unmute/all
    // /kick - ️ 이 API도 제거됨
    // 이 API들은 모두 제거되고 /control API로 통합됨

    // ========== 방 삭제 API ==========

    /**
     * 세션(룸) 삭제 요청 (호스트 인증 필요)
     */
    @DeleteMapping("/room/{roomCode}")
    public ResponseEntity<?> deleteRoom(@PathVariable String roomCode, Authentication authentication) {
        try {
            Long userId = extractUserIdFromAuthentication(authentication);
            if (userId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("유효하지 않은 사용자 정보입니다"));
            }

            log.info("세션(룸) 삭제 요청. roomCode: {}, requester ID: {}", roomCode, userId);

            if (authentication == null || !authentication.isAuthenticated()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("로그인이 필요합니다"));
            }

            if (!isHostOfRoom(userId, roomCode)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new ErrorResponse("호스트만 방을 삭제할 수 있습니다"));
            }

            liveKitService.deleteRoom(roomCode);
            roomService.endRoom(roomCode);

            log.info("세션(룸) 삭제 완료: roomCode={}", roomCode);
            return ResponseEntity.ok().body("세션(룸) 삭제 완료");

        } catch (Exception e) {
            log.error("세션(룸) 삭제 실패: roomCode={}", roomCode, e);
            return ResponseEntity.internalServerError()
                    .body(new ErrorResponse("세션 삭제 실패: " + e.getMessage()));
        }
    }

    // ========== 응답 DTO 클래스들 ==========

    public static class ErrorResponse {
        private String message;
        private boolean success = false;

        public ErrorResponse(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }

        public boolean isSuccess() {
            return success;
        }
    }

    public static class SimpleResponse {
        private boolean success;
        private String message;

        public SimpleResponse(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }
    }

    // ========== 헬퍼 메서드들 ==========

    private boolean isHostOfRoom(Long userId, String roomCode) {
        try {
            Optional<RoomEntity> roomOpt = roomService.findByRoomCode(roomCode);
            if (roomOpt.isEmpty()) {
                log.warn("방을 찾을 수 없음: {}", roomCode);
                return false;
            }

            RoomEntity room = roomOpt.get();
            boolean isHost = userId.equals(room.getHostUserId());
            log.info("호스트 권한 확인: userId={}, hostUserId={}, isHost={}",
                    userId, room.getHostUserId(), isHost);
            return isHost;
        } catch (Exception e) {
            log.error("호스트 권한 확인 실패: userId={}, roomCode={}", userId, roomCode, e);
            return false;
        }
    }

    private Long extractUserIdFromAuthentication(Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            return null;
        }
        try {
            if (authentication.getPrincipal() instanceof com.vims.user.entity.User) {
                com.vims.user.entity.User user = (com.vims.user.entity.User) authentication.getPrincipal();
                return user.getId();
            } else {
                log.warn("Principal이 User 엔티티가 아님: {}", authentication.getPrincipal().getClass().getName());
                return null;
            }
        } catch (Exception e) {
            log.warn("JWT 토큰에서 사용자 ID를 추출할 수 없습니다: {}", e.getMessage());
            return null;
        }
    }
}
