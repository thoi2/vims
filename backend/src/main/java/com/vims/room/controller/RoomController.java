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

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
@Slf4j
public class RoomController {

    private final RoomService roomService;
    private final LiveKitService liveKitService;

    // ========== 기존 API들 ==========

    /**
     * 회의실 생성
     */
    @PostMapping("/create")
    public ResponseEntity<CreateRoomResponse> createRoom(@RequestBody CreateRoomRequest request) {
        log.info("Creating room: {}", request.getTitle());

        CreateRoomResponse response = roomService.createRoom(request);

        log.info("Room created successfully: {} with code: {}", response.getTitle(), response.getRoomCode());

        return ResponseEntity.ok(response);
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
     * 회의실 참여 (LiveKit 토큰 발급)
     */
    @PostMapping("/join")
    public ResponseEntity<?> joinRoom(@Valid @RequestBody RoomJoinRequestDto request) {
        try {
            log.info("회의실 참여 요청. roomCode: {}, participantName: {}, isGuest: {}",
                    request.getRoomCode(), request.getParticipantName(), request.getIsGuest());

            RoomJoinResponseDto response = roomService.joinRoom(request);

            log.info("회의실 참여 성공. participantId: {}", response.getParticipantId());
            return ResponseEntity.ok(response);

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
    //방삭제
    /**
     /**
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

            // ✅ 2. 현재 사용자 ID 추출
            Long currentUserId = Long.parseLong(authentication.getName());

            // ✅ 3. 방 정보 조회 및 호스트 권한 확인
            Optional<RoomEntity> roomOpt = roomService.findByRoomCode(roomCode);
            if (roomOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            RoomEntity room = roomOpt.get();

            // ✅ 4. 호스트 권한 검증 (간단 버전)
            if (!room.getHostUserId().equals(currentUserId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new ErrorResponse("방장만 삭제할 수 있습니다"));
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
