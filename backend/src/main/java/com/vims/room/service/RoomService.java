package com.vims.room.service;

import com.vims.notification.event.CreateRoomEvent;
import com.vims.room.dto.*;
import com.vims.room.entity.RoomEntity;
import com.vims.room.entity.Participant;
import com.vims.room.repository.RoomRepository;
import com.vims.room.repository.ParticipantRepository;
import com.vims.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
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
    private final ApplicationEventPublisher eventPublisher;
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

            log.info("Room created: {} with code: {} by user: {}",
                    savedRoom.getTitle(), roomCode, savedRoom.getHostUserId());
            if (request.getCourseCode() != null){
                log.info("in create Room: 슈벌탱 왜 안돼 알림이 안돼");
                log.info("in create Room: courseID{}, roomCode {}, roomTitle {}", request.getCourseId(),room.getRoomCode(),room.getTitle()) ;
                eventPublisher.publishEvent(new CreateRoomEvent(request.getCourseId(),room.getTitle(),room.getRoomCode()));

            }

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

        // 3. 참여자 정보 저장 (게스트로 간주)
        Participant participant = createParticipant(room, request);
        participant = participantRepository.save(participant);

        // 4. 참여자 정보만 반환 (LiveKit 토큰은 컨트롤러에서 처리)
        return RoomJoinResponseDto.builder()
                .roomName(room.getTitle())
                .participantName(request.getParticipantName())
                .participantId(participant.getId())
                .build();
    }

    // ========== ✅ 새로 추가: 통합된 나가기 처리 ==========


    /**
     * ✅ 단순한 개별 나가기 처리 (호스트 분기 완전 제거)
     */
    // RoomService.java - 호스트 감지 로직 제거, 단순한 개별 처리만

    /**
     * ✅ 단순한 개별 나가기 처리 (호스트 감지 제거)
     */
    @Transactional
    public LeaveRoomResponse leaveRoom(RoomLeaveRequestDto request) {
        log.info("참가자 나가기 처리. roomCode: {}, participantName: {}",
                request.getRoomCode(), request.getParticipantName());

        LocalDateTime leftAt = LocalDateTime.now();

        // 1. 회의실 존재 확인
        RoomEntity room = roomRepository.findByRoomCode(request.getRoomCode())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회의실입니다: " + request.getRoomCode()));

        // 2. 참가자 나가기 시간 업데이트
        int updatedRows = updateParticipantLeftTime(room.getId(), request.getParticipantName(), leftAt);

        if (updatedRows == 0) {
            log.warn("업데이트할 참가자를 찾을 수 없음. roomCode: {}, participantName: {}",
                    request.getRoomCode(), request.getParticipantName());
        } else {
            log.info("참가자 나가기 시간 업데이트 완료. updatedRows: {}", updatedRows);
        }

        return new LeaveRoomResponse(
                true,
                "참가자 나가기 기록이 업데이트되었습니다.",
                request.getParticipantName(),
                request.getRoomCode(),
                leftAt
        );
    }

    /**
     * ✅ 참가자 업데이트 로직 수정 (userId 기반 + totalDuration 계산)
     */
    private int updateParticipantLeftTime(Long roomId, String participantName, LocalDateTime leftAt) {
        // 활성 참가자들 조회
        List<Participant> activeParticipants = participantRepository.findByRoomIdAndLeftAtIsNull(roomId);

        int updatedCount = 0;

        log.debug("활성 참가자 수: {}, 찾는 이름: '{}'", activeParticipants.size(), participantName);

        for (Participant participant : activeParticipants) {
            boolean shouldUpdate = false;

            // ✅ 게스트인 경우: guestName으로 비교
            if (participant.getUserId() == null && participant.getGuestName() != null) {
                if (participant.getGuestName().equals(participantName)) {
                    shouldUpdate = true;
                    log.debug("게스트 참가자 매칭: {}", participantName);
                }
            }
            // ✅ 로그인 유저인 경우: userId로 비교 (닉네임 사용 안함)
            else if (participant.getUserId() != null) {
                try {
                    // participantName을 userId로 변환해서 비교
                    Long requestUserId = Long.parseLong(participantName);
                    if (participant.getUserId().equals(requestUserId)) {
                        shouldUpdate = true;
                        log.debug("로그인 유저 매칭: userId={}", requestUserId);
                    }
                } catch (NumberFormatException e) {
                    log.debug("participantName이 숫자가 아님 (게스트일 가능성): '{}'", participantName);
                }
            }

            // ✅ 매칭된 참가자 업데이트
            if (shouldUpdate) {
                participant.setLeftAt(leftAt);

                // ✅ totalDuration 계산 (joinedAt과 leftAt 비교)
                long durationMinutes = java.time.Duration.between(participant.getJoinedAt(), leftAt).toMinutes();
                participant.setTotalDuration((int) durationMinutes);

                participantRepository.save(participant);
                updatedCount++;

                log.info("참가자 업데이트 완료: {} (duration: {}분)", participantName, durationMinutes);
                break; // 첫 번째 매칭만 처리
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

    private Participant createParticipant(RoomEntity room, RoomJoinRequestDto request) {
        Participant participant = new Participant();
        participant.setRoom(room);
        participant.setJoinedAt(LocalDateTime.now());

        // 항상 게스트로 처리
        participant.setGuestName(request.getParticipantName());  // 게스트 이름
        if (request.getUserId() != null) {
            participant.setUserId(request.getUserId());
        } else {
            participant.setUserId(null);  // 게스트는 userId가 null
        }
        

        return participant;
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

    /** Host를 participants 테이블에 즉시 추가 */
    @Transactional
    public void addHostAsParticipant(Long roomId, Long hostUserId) {
        if (roomId == null || hostUserId == null) {
            log.warn("addHostAsParticipant skipped: roomId={}, hostUserId={}", roomId, hostUserId);
            return;
        }

        // 중복 방지
        boolean exists = participantRepository.existsByRoomIdAndUserId(roomId, hostUserId);
        if (exists) {
            log.info("Host already present in participants: roomId={}, userId={}", roomId, hostUserId);
            return;
        }

        // 조회 쿼리 없이 프록시로 참조만 가져와도 OK (외래키만 필요한 경우)
        RoomEntity roomRef = roomRepository.getReferenceById(roomId);

        Participant p = new Participant();
        p.setRoom(roomRef);
        p.setUserId(hostUserId);
        p.setJoinedAt(LocalDateTime.now());
        p.setIsPresenter(true);
        p.setTotalDuration(0);

        participantRepository.save(p);
        log.info("Host inserted into participants: roomId={}, userId={}",
                roomId, hostUserId);
    }
}
