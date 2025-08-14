package com.vims.room.service;

import com.vims.room.dto.*;
import com.vims.room.entity.RoomEntity;
import com.vims.room.entity.Participant;
import com.vims.room.repository.RoomRepository;
import com.vims.room.repository.ParticipantRepository;
import com.vims.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
@RequiredArgsConstructor
@Slf4j
public class RoomService {

    private final RoomRepository roomRepository;
    private final ParticipantRepository participantRepository;
    private final UserRepository userRepository;

    // ========== 기존 메서드들 (그대로 유지) ==========

    @Transactional
    public CreateRoomResponse createRoom(CreateRoomRequest request) {
        try {
            // 호스트 사용자 확인
            if (!userRepository.existsById(request.getHostUserId())) {
                throw new IllegalArgumentException("존재하지 않는 사용자입니다");
            }

            // 고유한 room_code 생성
            String roomCode = generateUniqueRoomCode();

            RoomEntity room = new RoomEntity();
            room.setTitle(request.getTitle().trim());
            room.setDescription(request.getDescription());
            room.setRoomCode(roomCode);
            room.setHostUserId(request.getHostUserId());
            room.setMaxParticipants(request.getMaxParticipants());
            room.setPassword(request.getPassword());
            room.setIsRecordingEnabled(request.getIsRecordingEnabled());
            room.setScheduledStartTime(request.getScheduledStartTime());
            room.setScheduledEndTime(request.getScheduledEndTime());
            room.setIsOpenToEveryone(request.getIsOpenToEveryone());
            room.setCreatedAt(LocalDateTime.now());

            RoomEntity savedRoom = roomRepository.save(room);

            // ✅ 호스트를 Participant로 자동 추가
            Participant hostParticipant = new Participant();
            hostParticipant.setRoom(savedRoom);
            hostParticipant.setUserId(request.getHostUserId()); // 로그인 유저 ID
            hostParticipant.setGuestName(null);
            hostParticipant.setJoinedAt(LocalDateTime.now());
            hostParticipant.setIsPresenter(true); // 호스트는 presenter로 지정 가능(옵션)
            participantRepository.save(hostParticipant);

            log.info("Room created: {} with code: {} by user: {}",
                    savedRoom.getTitle(), roomCode, savedRoom.getHostUserId());

            return CreateRoomResponse.builder()
                    .id(savedRoom.getId())
                    .roomCode(savedRoom.getRoomCode())
                    .title(savedRoom.getTitle())
                    .description(savedRoom.getDescription())
                    .hostUserId(savedRoom.getHostUserId())
                    .maxParticipants(savedRoom.getMaxParticipants())
                    .isRecordingEnabled(savedRoom.getIsRecordingEnabled())
                    .isOpenToEveryone(savedRoom.getIsOpenToEveryone())
                    .scheduledStartTime(savedRoom.getScheduledStartTime())
                    .scheduledEndTime(savedRoom.getScheduledEndTime())
                    .createdAt(savedRoom.getCreatedAt())
                    .build();

        } catch (IllegalArgumentException e) {
            log.warn("잘못된 요청: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("회의실 생성 중 예외 발생", e);
            throw new RuntimeException("회의실 생성에 실패했습니다", e);
        }
    }


    public Optional<RoomEntity> findByRoomCode(String roomCode) {
        return roomRepository.findByRoomCode(roomCode);
    }

    public List<RoomEntity> getOpenRooms() {
        return roomRepository.findOpenRooms();
    }

    public List<RoomEntity> getUserRooms(Long hostUserId) {
        return roomRepository.findByHostUserId(hostUserId);
    }

    public List<RoomEntity> searchRooms(String keyword) {
        return roomRepository.findByTitleOrDescriptionContaining(keyword);
    }

    public Long getCurrentParticipantCount(String roomCode) {
        RoomEntity room = roomRepository.findByRoomCode(roomCode)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회의실입니다"));
        return participantRepository.countActiveParticipantsByRoomId(room.getId());
    }

    @Transactional(readOnly = true)
    public Optional<RoomInfoDto> getRoomInfoDto(String roomCode) {
        try {
            return roomRepository.findByRoomCodeWithHost(roomCode)
                    .map(this::convertToRoomInfoDto);
        } catch (Exception e) {
            log.error("회의실 정보 조회 실패. roomCode: {}", roomCode, e);
            return Optional.empty();
        }
    }

    @Transactional
    public RoomJoinResponseDto joinRoom(RoomJoinRequestDto request) {
        // 1. 회의실 존재 확인
        RoomEntity room = roomRepository.findByRoomCode(request.getRoomCode())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회의실입니다"));

        // 2. 참여자 수 확인
        Long currentParticipants = participantRepository.countActiveParticipantsByRoomId(room.getId());
        if (currentParticipants >= room.getMaxParticipants()) {
            throw new IllegalArgumentException("회의실 정원이 초과되었습니다");
        }

        // 3. 로그인 유저 여부 판단 후 참가자 생성
        Participant participant = createParticipant(room, request);
        participantRepository.save(participant);

        // 4. 응답
        return RoomJoinResponseDto.builder()
                .roomName(room.getTitle())
                .participantName(participant.getDisplayName()) // 로그인 유저면 username
                .participantId(participant.getId())
                .build();
    }

    /**
     * userId가 있으면 로그인 유저, 없으면 게스트로 참가자 생성
     */
    private Participant createParticipant(RoomEntity room, RoomJoinRequestDto request) {
        Participant participant = new Participant();
        participant.setRoom(room);
        participant.setJoinedAt(LocalDateTime.now());

        if (request.getUserId() != null) {
            // 로그인 유저
            participant.setUserId(request.getUserId());
            participant.setGuestName(null);
        } else {
            // 게스트
            participant.setUserId(null);
            participant.setGuestName(request.getParticipantName());
        }

        return participant;
    }

    // ========== ✅ 새로 추가: 통합된 나가기 처리 ==========

    /**
     * ✅ 단순한 개별 나가기 처리 (호스트 감지 제거)
     */
    @Transactional
    public LeaveRoomResponse leaveRoom(RoomLeaveRequestDto request) {
        log.info("참가자 나가기 처리 요청: {}", request);

        LocalDateTime leftAt = LocalDateTime.now();

        // 회의실 존재 여부 확인
        RoomEntity room = roomRepository.findByRoomCode(request.getRoomCode())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회의실입니다: " + request.getRoomCode()));

        // userId 우선 매칭 방식으로 참가자 퇴장 처리
        int updatedRows = updateParticipantLeftTime(room.getId(), request, leftAt);

        if (updatedRows == 0) {
            log.warn("업데이트할 참가자를 찾을 수 없음. 요청: {}", request);
        }

        return new LeaveRoomResponse(
                updatedRows > 0,
                "참가자 나가기 기록이 업데이트되었습니다.",
                request.getParticipantName(),
                request.getRoomCode(),
                leftAt
        );
    }

    /**
     * ✅ userId가 있으면 로그인 유저 우선 처리, 없으면 guestName 비교
     */
    private int updateParticipantLeftTime(Long roomId, RoomLeaveRequestDto request, LocalDateTime leftAt) {
        List<Participant> activeParticipants = participantRepository.findByRoomIdAndLeftAtIsNull(roomId);
        int updatedCount = 0;

        for (Participant participant : activeParticipants) {
            boolean shouldUpdate = false;

            // 1. 로그인 유저 매칭 (userId 필드 비교)
            if (request.getUserId() != null && participant.getUserId() != null) {
                if (participant.getUserId().equals(request.getUserId())) {
                    shouldUpdate = true;
                    log.debug("로그인 유저 매칭 성공: userId={}", request.getUserId());
                }
            }
            // 2. 게스트 매칭 (guestName 비교)
            else if (participant.getUserId() == null && participant.getGuestName() != null) {
                if (participant.getGuestName().equals(request.getParticipantName())) {
                    shouldUpdate = true;
                    log.debug("게스트 참가자 매칭 성공: guestName={}", request.getParticipantName());
                }
            }

            // 3. 매칭 시 퇴장 처리
            if (shouldUpdate) {
                participant.setLeftAt(leftAt);

                // 총 참여 시간 계산
                long durationMinutes = java.time.Duration.between(participant.getJoinedAt(), leftAt).toMinutes();
                participant.setTotalDuration((int) durationMinutes);

                participantRepository.save(participant);
                updatedCount++;

                log.info("참가자 퇴장 처리 완료: {} (duration: {}분)", participant.getDisplayName(), durationMinutes);
                break; // 첫 매칭 후 종료
            }
        }
        return updatedCount;
    }


    /**
     * 회의실 종료 처리 (rooms 테이블 업데이트)
     */
    private boolean endRoom(RoomEntity room, LocalDateTime endTime) {
        try {
            // actualEndTime 필드가 있다면 설정
            // room.setActualEndTime(endTime);

            // status 필드가 있다면 설정
            // room.setStatus("ENDED");

            // 현재는 scheduledEndTime만 업데이트
            room.setScheduledEndTime(endTime);
            roomRepository.save(room);

            return true;
        } catch (Exception e) {
            log.error("회의실 종료 처리 실패", e);
            return false;
        }
    }

    // ========== 기존 내부 메서드들 (그대로 유지) ==========

    private String generateUniqueRoomCode() {
        String roomCode;
        do {
            roomCode = generateRoomCode();
        } while (roomRepository.existsByRoomCode(roomCode));
        return roomCode;
    }

    private String generateRoomCode() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        Random random = new Random();
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < 6; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }

        return sb.toString();
    }

    private RoomInfoDto convertToRoomInfoDto(RoomEntity room) {
        String hostName = "Unknown";
        if (room.getHostUserId() != null) {
            hostName = userRepository.findById(room.getHostUserId())
                    .map(user -> user.getUsername())
                    .orElse("Unknown");
        }

        return RoomInfoDto.builder()
                .id(room.getId())
                .title(room.getTitle())
                .description(room.getDescription())
                .roomCode(room.getRoomCode())
                .hostName(hostName)
                .hostUserId(room.getHostUserId())
                .isOpenToEveryone(room.getIsOpenToEveryone())
                .maxParticipants(room.getMaxParticipants())
                .isRecordingEnabled(room.getIsRecordingEnabled())
                .scheduledStartTime(room.getScheduledStartTime())
                .scheduledEndTime(room.getScheduledEndTime())
                .createdAt(room.getCreatedAt())
                .build();
    }
}
