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

    // ========== 기존 API들 ==========

    /**
     * 회의실 생성 (LiveKit 토큰 발급 포함)
     */
    @PostMapping("/create")
    public ResponseEntity<?> createRoom(@RequestBody CreateRoomRequest request) {
        try {
            log.info("Creating room: {}", request.getTitle());

            // 1. RoomService에서 방 생성
            CreateRoomResponse response = roomService.createRoom(request);

            // 2. LiveKit 토큰 생성 (호스트용)
            String token = liveKitService.createHostToken(
                    response.getRoomCode(),
                    request.getParticipantName(), // 요청에서 받은 참가자 이름
                    request.getHostUserId()
            );

            // 3. 토큰을 포함한 응답 생성
            Map<String, Object> result = new HashMap<>();
            result.put("room", response);
            result.put("token", token);
            result.put("profileImageUrl", response.getProfileImageUrl());

            log.info("Room created successfully: {} with code: {}", response.getTitle(), response.getRoomCode());

            return ResponseEntity.ok(result);

        } catch (IllegalArgumentException e) {
            log.warn("회의실 생성 실패 - 잘못된 요청: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            log.error("회의실 생성 실패", e);
            return ResponseEntity.internalServerError()
                    .body(new ErrorResponse("회의실 생성에 실패했습니다"));
        }
    }


    /**
     * 회의실 참여 (LiveKit 토큰 발급)
     */
    @PostMapping("/join")
    public ResponseEntity<?> joinRoom(@Valid @RequestBody RoomJoinRequestDto request) {
        try {
            log.info("회의실 참여 요청. roomCode: {}, participantName: {}",
                    request.getRoomCode(), request.getParticipantName());

            // 1. RoomService에서 참여자 정보 저장
            RoomJoinResponseDto response = roomService.joinRoom(request);

            // 2. LiveKit 토큰 생성 (게스트용)
            String token = liveKitService.createGuestToken(
                    request.getRoomCode(),
                    request.getParticipantName(),
                    response.getParticipantId()
            );
            // 3. 토큰을 포함한 응답 생성
            Map<String, Object> result = new HashMap<>();
            result.put("token", token);
            result.put("profileImageUrl", response.getProfileImageUrl());


            log.info("회의실 참여 성공. 토큰 발급 완료");
            return ResponseEntity.ok(result);

        } catch (IllegalArgumentException e) {
            log.warn("회의실 참여 실패 - 잘못된 요청: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            log.error("회의실 참여 실패", e);
            return ResponseEntity.internalServerError()
                    .body(new ErrorResponse("회의실 참여에 실패했습니다"));
        }
    }

    /**
     * 회의실 코드로 조회
     */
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

    /**
     * 공개 회의실 목록 조회
     */
    @GetMapping("/open")
    public ResponseEntity<List<RoomEntity>> getOpenRooms() {
        log.info("Getting all open rooms");

        List<RoomEntity> openRooms = roomService.getOpenRooms();

        return ResponseEntity.ok(openRooms);
    }

    /**
     * 사용자별 회의실 목록 조회
     */
    @GetMapping("/user/{hostUserId}")
    public ResponseEntity<List<RoomEntity>> getUserRooms(@PathVariable Long hostUserId) {
        log.info("Getting rooms for user: {}", hostUserId);

        List<RoomEntity> userRooms = roomService.getUserRooms(hostUserId);

        return ResponseEntity.ok(userRooms);
    }

    /**
     * 회의실 검색
     */
    @GetMapping("/search")
    public ResponseEntity<List<RoomEntity>> searchRooms(@RequestParam String keyword) {
        log.info("Searching rooms with keyword: {}", keyword);

        List<RoomEntity> searchResults = roomService.searchRooms(keyword);

        return ResponseEntity.ok(searchResults);
    }

    // ========== 새로 추가된 API들 ==========

    /**
     * 회의실 정보 조회 (프론트엔드 RoomEntry에서 사용)
     */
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
            return ResponseEntity.internalServerError()
                    .body(new ErrorResponse("회의실 정보 조회에 실패했습니다"));
        }
    }

    
    /**
     * ✅ 회의실 나가기 (단순화된 API)
     */
    @PostMapping("/leave")
    public ResponseEntity<?> leaveRoom(@Valid @RequestBody RoomLeaveRequestDto request) {
        try {
            log.info("회의실 나가기 요청. roomCode: {}, participantName: {}",
                    request.getRoomCode(), request.getParticipantName());

            // ✅ 메서드명 변경: leaveRoomWithHostCheck → leaveRoom
            LeaveRoomResponse response = roomService.leaveRoom(request);

            log.info("회의실 나가기 처리 완료. roomCode: {}, participantName: {}",
                    request.getRoomCode(), request.getParticipantName());

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            log.warn("회의실 나가기 실패 - 잘못된 요청: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            log.error("회의실 나가기 처리 실패. request: {}", request, e);
            return ResponseEntity.internalServerError()
                    .body(new ErrorResponse("나가기 처리에 실패했습니다"));
        }
    }

    /**
     * 참가자 내쫓기
     */
    @PostMapping("/kick")
    public ResponseEntity<?> kickOut(@RequestBody KickOutRequestDto request) {
        try {
            log.info("참가자 내쫓기 요청. roomCode: {}, participants: {}",
                    request.getRoomCode(), request.getParticipantNames());

            // LiveKit 참가자 내쫓기 실행 (권한은 LiveKit API에서 확인)
            liveKitService.kickOut(request.getRoomCode(), request.getParticipantNames());

            log.info("참가자 내쫓기 완료: roomCode={}, participants={}", 
                    request.getRoomCode(), request.getParticipantNames());

            return ResponseEntity.ok(new SimpleResponse(true, "참가자 내쫓기가 완료되었습니다"));

        } catch (IllegalArgumentException e) {
            log.warn("참가자 내쫓기 실패 - 잘못된 요청: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            log.error("참가자 내쫓기 실패: roomCode={}, participants={}", 
                    request.getRoomCode(), request.getParticipantNames(), e);
            return ResponseEntity.internalServerError()
                    .body(new ErrorResponse("참가자 내쫓기에 실패했습니다: " + e.getMessage()));
        }
    }

    /**
     * 참가자 음소거
     */
    @PostMapping("/mute")
    public ResponseEntity<?> muteParticipants(@RequestBody MuteRequestDto request) {
        try {
                request.getRoomCode();
                request.getParticipantNames();
                request.getTrackSids();

            // LiveKit 참가자 음소거 실행
            liveKitService.ForceMute(request.getRoomCode(), request.getParticipantNames(), request.getTrackSids());

                    request.getRoomCode();
                    request.getParticipantNames();

            return ResponseEntity.ok(new SimpleResponse(true, "참가자 음소거가 완료되었습니다"));

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
                    request.getRoomCode();
                    request.getParticipantNames();
            return ResponseEntity.internalServerError()
                    .body(new ErrorResponse("참가자 음소거에 실패했습니다: " + e.getMessage()));
        }
    }

    /**
     * 참가자 음소거 해제
     */
    @PostMapping("/unmute")
    public ResponseEntity<?> unmuteParticipants(@RequestBody MuteRequestDto request) {
        try {
                    request.getRoomCode();
                    request.getParticipantNames();
                    request.getTrackSids();

            // LiveKit 참가자 음소거 해제 실행
            liveKitService.ForceUnMute(request.getRoomCode(), request.getParticipantNames(), request.getTrackSids());

                    request.getRoomCode();
                    request.getParticipantNames();

            return ResponseEntity.ok(new SimpleResponse(true, "참가자 음소거 해제가 완료되었습니다"));

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
                    request.getRoomCode();
                    request.getParticipantNames();
            return ResponseEntity.internalServerError()
                    .body(new ErrorResponse("참가자 음소거 해제에 실패했습니다: " + e.getMessage()));
        }
    }


    /*
     * 세션(룸) 삭제 요청 (호스트 인증 필요)
     */
    @DeleteMapping("/room/{roomCode}")
    public ResponseEntity<?> deleteRoom(@PathVariable String roomCode, Authentication authentication) {
        try {
            log.info("세션(룸) 삭제 요청: {}", roomCode);

            // ✅ 1. 인증 확인
            if (authentication == null || !authentication.isAuthenticated()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("로그인이 필요합니다"));
            }


            // ✅ 3. 방 정보 조회 및 호스트 권한 확인
            Optional<RoomEntity> roomOpt = roomService.findByRoomCode(roomCode);
            if (roomOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            // ✅ 5. LiveKit 세션 삭제 실행
            liveKitService.deleteRoom(roomCode);

            log.info("세션(룸) 삭제 완료: {}", roomCode);
            return ResponseEntity.ok().body("세션(룸) 삭제 완료");

        } catch (NumberFormatException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("잘못된 사용자 정보"));
        } catch (Exception e) {
            log.error("세션(룸) 삭제 실패: {}", roomCode, e);
            return ResponseEntity.internalServerError()
                    .body(new ErrorResponse("세션 삭제 실패: " + e.getMessage()));
        }
    }

    // ========== 응답 DTO 클래스들 ==========

    /**
     * 에러 응답 DTO
     */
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

    /**
     * 간단한 응답 DTO
     */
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
}
