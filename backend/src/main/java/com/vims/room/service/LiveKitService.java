package com.vims.room.service;

import io.livekit.server.AccessToken;
import io.livekit.server.RoomJoin;
import io.livekit.server.RoomName;
import com.google.gson.Gson;
import com.vims.user.repository.UserRepository;
import com.vims.room.repository.RoomRepository;
import com.vims.room.entity.RoomEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class LiveKitService {

    @Value("${livekit.api.key:your-api-key}")
    private String apiKey;

    @Value("${livekit.api.secret:your-api-secret}")
    private String apiSecret;

    @Value("${livekit.url:ws://localhost:7880}")
    private String
            livekitUrl;

    private final UserRepository userRepository;
    private final RoomRepository roomRepository;

    public LiveKitService(UserRepository userRepository, RoomRepository roomRepository) {
        this.userRepository = userRepository;
        this.roomRepository = roomRepository;
    }

    /**
     * ✅ 프로필 이미지와 메타데이터 포함된 LiveKit 토큰 생성
     */
    public String generateToken(String roomCode, String participantName, Long participantId) {
        try {
            AccessToken token = new AccessToken(apiKey, apiSecret);

            // ✅ 방 정보 조회
            RoomEntity room = roomRepository.findByRoomCode(roomCode)
                    .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회의실입니다: " + roomCode));

            // ✅ 게스트/호스트 판단
            boolean isGuest = (participantId == null);
            boolean isHost = !isGuest && room.getHostUserId() != null && room.getHostUserId().equals(participantId);

            // ✅ 사용자 정보 조회 (게스트가 아닌 경우만)
            var user = isGuest ? null : userRepository.findById(participantId).orElse(null);

            if (!isGuest && user == null) {
                throw new IllegalArgumentException("존재하지 않는 사용자입니다: " + participantId);
            }

            // ✅ 참여자 식별자
            String identity = isGuest ? "guest_" + participantName : participantId + "_" + participantName;

            // ✅ 프로필 이미지 포함된 메타데이터
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("participantId", participantId);
            metadata.put("username", user != null ? user.getUsername() : participantName);
            metadata.put("profileImageUrl", user != null ? user.getProfileImageUrl() : null); // ✅ 프로필 이미지
            metadata.put("isGuest", isGuest);
            metadata.put("isHost", isHost);

            // ✅ 추가 사용자 정보 (필요한 경우)
            if (user != null) {
                metadata.put("email", user.getEmail());
                metadata.put("userId", user.getId());
            }

            // ✅ 토큰 설정
            token.setName(participantName);
            token.setIdentity(identity);
            token.setMetadata(new Gson().toJson(metadata)); // ✅ 메타데이터 추가
            token.addGrants(new RoomJoin(true), new RoomName(roomCode));

            // 토큰 유효시간 설정 (4시간)
            token.setTtl(4 * 60 * 60);

            String tokenString = token.toJwt();

            log.info("LiveKit 토큰 생성 완료 - Room: {}, Participant: {}, ProfileImage: {}",
                    roomCode, participantName, user != null ? user.getProfileImageUrl() : "없음");

            return tokenString;

        } catch (Exception e) {
            log.error("LiveKit 토큰 생성 실패. room: {}, participant: {}", roomCode, participantName, e);
            throw new RuntimeException("토큰 생성에 실패했습니다", e);
        }
    }

    /**
     * LiveKit 세션(룸) 삭제 (모든 참가자 연결 해제)
     */
    public void deleteRoom(String roomCode) {
        try {
            String apiUrl = livekitUrl.replace("ws://", "http://").replace("wss://", "https://");
            if (!apiUrl.endsWith("/")) apiUrl += "/";
            apiUrl += "twirp/livekit.RoomService/DeleteRoom";

            // Admin API JWT
            AccessToken token = new AccessToken(apiKey, apiSecret);
            String adminJwt = token.toJwt();

            Map<String, String> body = Map.of("room", roomCode);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(adminJwt);

            RestTemplate restTemplate = new RestTemplate();
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(body, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(apiUrl, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("LiveKit Room 삭제 성공: {}", roomCode);
            } else {
                log.error("LiveKit Room 삭제 실패: {} - {}", roomCode, response.getStatusCode());
                throw new RuntimeException("LiveKit Room 삭제 실패: " + response.getStatusCode());
            }
        } catch (Exception e) {
            log.error("LiveKit Room 삭제 중 예외 발생: {}", roomCode, e);
            throw new RuntimeException("LiveKit Room 삭제에 실패했습니다: " + e.getMessage(), e);
        }
    }
}
