package com.vims.room.service;

import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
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
            room.setCourseId(request.getCourseId());
            room.setIsClosed(false);

            RoomEntity savedRoom = roomRepository.save(room);

//            // ✅ 호스트를 Participant로 자동 추가
//            Participant hostParticipant = new Participant();
//            hostParticipant.setRoom(savedRoom);
//            hostParticipant.setUserId(request.getHostUserId()); // 로그인 유저 ID
//            hostParticipant.setGuestName(null);
//            hostParticipant.setJoinedAt(LocalDateTime.now());
//            hostParticipant.setIsPresenter(true); // 호스트는 presenter로 지정 가능(옵션)
//            participantRepository.save(hostParticipant);

            log.info("Room created: {} with code: {} by user: {}",
                    savedRoom.getTitle(), roomCode, savedRoom.getHostUserId());
            if (request.getCourseCode() != null){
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
        // Long currentParticipants = participantRepository.countActiveParticipantsByRoomId(room.getId());
        // if (currentParticipants >= room.getMaxParticipants()) {
        //     throw new IllegalArgumentException("회의실 정원이 초과되었습니다");
        // }

        // 3. 로그인 유저 여부 판단 후 참가자 생성
        Participant participant = createParticipant(room, request);
        participantRepository.save(participant);

        // 4. 응답
        return RoomJoinResponseDto.builder()
                .roomName(room.getTitle())
                .participantName(participant.getGuestName()) // 로그인 유저면 username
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

        // 1) 기본 표시 이름 결정: 요청 닉네임 > 유저 username > "Guest"
        String baseName = null;
        if (request.getParticipantName() != null && !request.getParticipantName().trim().isEmpty()) {
            baseName = request.getParticipantName().trim();
        } else if (request.getUserId() != null) {
            baseName = userRepository.findById(request.getUserId())
                    .map(u -> u.getUsername())
                    .filter(s -> s != null && !s.isBlank())
                    .orElse("User-" + request.getUserId());
        } else {
            baseName = "Guest";
        }

        // 2) 활성 참가자 기준 닉네임 유니크 보정
        String uniqueName = ensureUniqueActiveDisplayName(room.getId(), baseName);

        // 3) 공통 저장 규칙: 유저/게스트 모두 guestName에 저장 (표시용)
        participant.setGuestName(uniqueName);

        // 4) 유저면 userId도 같이 기록
        if (request.getUserId() != null) {
            participant.setUserId(request.getUserId());
        }

        return participant;
    }

    /** 같은 방에서 중복이면 "이름 (2)", "이름 (3)"… 붙임. 너무 많으면 UUID fallback */
    private String ensureUniqueActiveDisplayName(Long roomId, String rawName) {
        String base = (rawName == null || rawName.trim().isEmpty()) ? "Guest" : rawName.trim();

        // 그대로 가능하면 바로 리턴
        if (!participantRepository.existsByRoom_IdAndUserIdIsNullAndGuestName(roomId, base)) {
            return base;
        }

        // (2)부터 시도
        for (int i = 2; i <= 50; i++) {
            String candidate = base + " (" + i + ")";
            if (!participantRepository.existsByRoom_IdAndUserIdIsNullAndGuestName(roomId, candidate)) {
                return candidate;
            }
        }

        // 너무 많으면 UUID로 폴백
        return base + "-" + UUID.randomUUID().toString().substring(0, 8);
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
    @Transactional
    public boolean endRoom(String roomCode) {
        try {
            RoomEntity room = roomRepository.findByRoomCode(roomCode)
                    .orElseThrow(() -> new IllegalArgumentException("해당 코드의 방이 없습니다: " + roomCode));

            room.setIsClosed(true);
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
