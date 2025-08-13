package com.vims.room.service;

import io.livekit.server.AccessToken;
import io.livekit.server.RoomJoin;
import io.livekit.server.RoomName;
import io.livekit.server.RoomAdmin;
import io.livekit.server.RoomCreate;
import io.livekit.server.CanPublishData;
import io.livekit.server.RoomRecord;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import com.vims.room.repository.RoomRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.ArrayList;

@Service
@Slf4j
public class LiveKitService {

    @Value("${livekit.api.key:your-api-key}")
    private String apiKey;

    @Value("${livekit.api.secret:your-api-secret}")
    private String apiSecret;

    @Value("${livekit.url:http://localhost:7880}")
    private String livekitUrl;

    private final RoomRepository roomRepository;
    private final RoomServiceClient roomServiceClient;

    public LiveKitService(RoomRepository roomRepository, RoomServiceClient roomServiceClient) {
        this.roomRepository = roomRepository;
        this.roomServiceClient = roomServiceClient;
    }

    /**
     * 호스트용 토큰 생성 (방 생성 권한 포함)
     */
    public String createHostToken(String roomCode, String participantName, Long participantId) {
        try {
            AccessToken token = new AccessToken(apiKey, apiSecret);

            token.setName(participantName);
            token.setIdentity(participantName);

            token.addGrants(
                    new RoomJoin(true),
                    new RoomName(roomCode),
                    new RoomAdmin(true),
                    new RoomCreate(true),
                    new CanPublishData(true),
                    new RoomRecord(true)
            );

            String tokenString = token.toJwt();
            log.info("LiveKit 호스트 토큰 생성 성공: {}", tokenString);
            return tokenString;

        } catch (Exception e) {
            log.error("LiveKit 호스트 토큰 생성 실패. room: {}, participant: {}", roomCode, participantName, e);
            throw new RuntimeException("호스트 토큰 생성에 실패했습니다", e);
        }
    }

    /**
     * 게스트용 토큰 생성 (기본 참가 권한만)
     */
    public String createGuestToken(String roomCode, String participantName, Long participantId) {
        try {
            AccessToken token = new AccessToken(apiKey, apiSecret);

            token.setName(participantName);
            token.setIdentity(participantName);

            token.addGrants(
                    new RoomJoin(true),
                    new RoomName(roomCode)
            );

            String tokenString = token.toJwt();
            log.info("LiveKit 게스트 토큰 생성 성공: {}", tokenString);
            return tokenString;

        } catch (Exception e) {
            log.error("LiveKit 게스트 토큰 생성 실패. room: {}, participant: {}", roomCode, participantName, e);
            throw new RuntimeException("게스트 토큰 생성에 실패했습니다", e);
        }
    }

    /**
     * LiveKit 세션(룸) 삭제 (기존 정상 작동 코드 유지)
     */
    public void deleteRoom(String roomCode) {
        try {
            log.info("🔍 [LiveKitService] Room 삭제 시작: {}", roomCode);

            if (roomServiceClient == null) {
                log.error("❌ [LiveKitService] RoomServiceClient가 NULL입니다.");
                throw new RuntimeException("RoomServiceClient가 초기화되지 않았습니다.");
            }

            log.info("🔍 [LiveKitService] RoomServiceClient.deleteRoom() 호출 시작");
            long startTime = System.currentTimeMillis();

            try {
                retrofit2.Call<Void> call = roomServiceClient.deleteRoom(roomCode);
                retrofit2.Response<Void> response = call.execute();

                long endTime = System.currentTimeMillis();
                long duration = endTime - startTime;

                log.info("🔍 [LiveKitService] DeleteRoom API 응답 상태 코드: {}", response.code());
                log.info("🔍 [LiveKitService] DeleteRoom API 응답 성공 여부: {}", response.isSuccessful());
                log.info("🔍 [LiveKitService] API 응답 시간: {}ms", duration);

                if (!response.isSuccessful()) {
                    log.error("❌ [LiveKitService] DeleteRoom API 호출 실패: code={}, message={}",
                            response.code(), response.message());
                    throw new RuntimeException("방 삭제 API 호출 실패: " + response.code());
                }

                log.info("✅ [LiveKitService] Room 삭제 성공: {}", roomCode);

            } catch (java.io.IOException e) {
                log.error("❌ [LiveKitService] DeleteRoom API 네트워크 오류: {}", e.getMessage());
                throw new RuntimeException("네트워크 오류로 방 삭제 실패", e);
            }

        } catch (Exception e) {
            log.error("❌ [LiveKitService] Room 삭제 실패: roomCode={}", roomCode, e);
            throw new RuntimeException("LiveKit Room 삭제에 실패했습니다", e);
        }
    }

    /**
     * LiveKit 방의 참가자 목록 조회 (기존 정상 작동 코드 유지)
     */
    public List<LivekitModels.ParticipantInfo> listParticipants(String roomCode) {
        log.info("👥 [LiveKitService] 참가자 목록 조회 시작: {}", roomCode);

        if (roomServiceClient == null) {
            log.error("❌ [LiveKitService] RoomServiceClient가 NULL입니다.");
            throw new RuntimeException("RoomServiceClient가 초기화되지 않았습니다.");
        }

        try {
            long startTime = System.currentTimeMillis();

            var call = roomServiceClient.listParticipants(roomCode);
            var participants = call.execute().body();

            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;

            if (participants != null) {
                log.info("✅ [LiveKitService] 참가자 목록 조회 성공: {}명 ({}ms)", participants.size(), duration);

                for (int i = 0; i < participants.size(); i++) {
                    var participant = participants.get(i);
                    log.info("👤 [LiveKitService] 참가자 {}: identity={}, name={}",
                            i + 1, participant.getIdentity(), participant.getName());

                    if (participant.getTracksCount() > 0) {
                        for (int j = 0; j < participant.getTracksCount(); j++) {
                            var track = participant.getTracks(j);
                            log.info("🎵 [LiveKitService] - 트랙 {}: sid={}, type={}, muted={}",
                                    j + 1, track.getSid(), track.getType(), track.getMuted());
                        }
                    }
                }
            }

            return participants != null ? participants : new ArrayList<>();

        } catch (Exception e) {
            log.error("❌ [LiveKitService] 참가자 목록 조회 실패: roomCode={}", roomCode, e);
            throw new RuntimeException("참가자 목록 조회에 실패했습니다", e);
        }
    }

    /**
     * LiveKit 참가자 내쫓기 (기존 정상 작동 코드 유지, listParticipants 호출 제거)
     */
    public void kickOut(String roomCode, String participantName, String participantIdentity) {
        log.info("🚪 [LiveKitService] 참가자 내쫓기 시작: room={}, participant={}", roomCode, participantName);

        if (roomServiceClient == null) {
            log.error("❌ [LiveKitService] RoomServiceClient가 NULL입니다.");
            throw new RuntimeException("RoomServiceClient가 초기화되지 않았습니다.");
        }

        String identityToRemove = participantIdentity != null && !participantIdentity.isEmpty()
                ? participantIdentity : participantName;

        if (identityToRemove == null || identityToRemove.isEmpty()) {
            log.warn("⚠️ [LiveKitService] 내쫓을 참가자 식별자가 비어있습니다: roomCode={}", roomCode);
            return;
        }

        try {
            log.info("🔍 [LiveKitService] RemoveParticipant API 호출 시작: {}", identityToRemove);
            long startTime = System.currentTimeMillis();

            retrofit2.Call<Void> call = roomServiceClient.removeParticipant(roomCode, identityToRemove);
            retrofit2.Response<Void> response = call.execute();

            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;

            log.info("🔍 [LiveKitService] RemoveParticipant API 응답: code={}, success={}, time={}ms",
                    response.code(), response.isSuccessful(), duration);

            if (!response.isSuccessful()) {
                log.error("❌ [LiveKitService] RemoveParticipant API 호출 실패: code={}", response.code());
                throw new RuntimeException("참가자 내쫓기 API 호출 실패: " + response.code());
            }

            log.info("✅ [LiveKitService] 참가자 내쫓기 성공: {}", identityToRemove);

        } catch (java.io.IOException e) {
            log.error("❌ [LiveKitService] RemoveParticipant API 네트워크 오류: {}", e.getMessage());
            throw new RuntimeException("네트워크 오류로 참가자 내쫓기 실패", e);
        } catch (Exception e) {
            log.error("❌ [LiveKitService] 참가자 내쫓기 실패: room={}, identity={}", roomCode, identityToRemove, e);
            throw new RuntimeException("참가자 내쫓기에 실패했습니다", e);
        }
    }

    /**
     * 오디오 트랙만 음소거
     */
    public void muteAudio(String roomCode, List<String> participantNames, List<String> audioTrackSids) {
        log.info("🔇 [LiveKitService] 오디오 음소거 시작: room={}, participants={}", roomCode, participantNames);
        muteTracksInternal(roomCode, participantNames, audioTrackSids, true, "오디오");
    }

    /**
     * 비디오 트랙만 음소거
     */
    public void muteVideo(String roomCode, List<String> participantNames, List<String> videoTrackSids) {
        log.info("📹 [LiveKitService] 비디오 음소거 시작: room={}, participants={}", roomCode, participantNames);
        muteTracksInternal(roomCode, participantNames, videoTrackSids, true, "비디오");
    }

    /**
     * 화면공유 트랙 음소거
     */
    public void muteScreenShare(String roomCode, List<String> participantNames, List<String> screenTrackSids) {
        log.info("🖥️ [LiveKitService] 화면공유 음소거 시작: room={}, participants={}", roomCode, participantNames);
        muteTracksInternal(roomCode, participantNames, screenTrackSids, true, "화면공유");
    }

    /**
     * 모든 트랙 음소거
     */
    public void muteAll(String roomCode, List<String> participantNames, List<String> allTrackSids) {
        log.info("🔇📹 [LiveKitService] 전체 음소거 시작: room={}, participants={}", roomCode, participantNames);
        muteTracksInternal(roomCode, participantNames, allTrackSids, true, "전체");
    }

    /**
     * 오디오 트랙 음소거 해제
     */
    public void unmuteAudio(String roomCode, List<String> participantNames, List<String> audioTrackSids) {
        log.info("🔊 [LiveKitService] 오디오 음소거 해제 시작: room={}, participants={}", roomCode, participantNames);
        muteTracksInternal(roomCode, participantNames, audioTrackSids, false, "오디오");
    }

    /**
     * 비디오 트랙 음소거 해제
     */
    public void unmuteVideo(String roomCode, List<String> participantNames, List<String> videoTrackSids) {
        log.info("📹 [LiveKitService] 비디오 음소거 해제 시작: room={}, participants={}", roomCode, participantNames);
        muteTracksInternal(roomCode, participantNames, videoTrackSids, false, "비디오");
    }

    /**
     * 화면공유 트랙 음소거 해제
     */
    public void unmuteScreenShare(String roomCode, List<String> participantNames, List<String> screenTrackSids) {
        log.info("🖥️ [LiveKitService] 화면공유 음소거 해제 시작: room={}, participants={}", roomCode, participantNames);
        muteTracksInternal(roomCode, participantNames, screenTrackSids, false, "화면공유");
    }

    /**
     * 모든 트랙 음소거 해제
     */
    public void unmuteAll(String roomCode, List<String> participantNames, List<String> allTrackSids) {
        log.info("🔊📹 [LiveKitService] 전체 음소거 해제 시작: room={}, participants={}", roomCode, participantNames);
        muteTracksInternal(roomCode, participantNames, allTrackSids, false, "전체");
    }

    /**
     * 음소거/음소거 해제 공통 로직 (타입 오류 수정된 버전)
     */
    private void muteTracksInternal(String roomCode, List<String> participantNames, List<String> trackSids,
                                    boolean mute, String trackType) {
        if (participantNames == null || participantNames.isEmpty()) {
            log.warn("⚠️ [LiveKitService] 참가자 목록이 비어있습니다: roomCode={}", roomCode);
            return;
        }

        if (trackSids == null || trackSids.isEmpty()) {
            log.warn("⚠️ [LiveKitService] 트랙 SID 목록이 비어있습니다: roomCode={}", roomCode);
            return;
        }

        if (roomServiceClient == null) {
            log.error("❌ [LiveKitService] RoomServiceClient가 NULL입니다");
            throw new RuntimeException("RoomServiceClient가 초기화되지 않았습니다.");
        }

        List<String> failureList = new ArrayList<>();
        String action = mute ? "음소거" : "음소거 해제";

        for (String participantName : participantNames) {
            try {
                log.info("🎵 [LiveKitService] 참가자 {} {} {} 시작", participantName, trackType, action);

                for (String trackSid : trackSids) {
                    try {
                        // ✅ 타입 확인 없이 var 사용하거나 적절한 타입 지정
                        var call = roomServiceClient.mutePublishedTrack(roomCode, participantName, trackSid, mute);
                        var response = call.execute();

                        if (!response.isSuccessful()) {
                            log.error("❌ [LiveKitService] 트랙 {} 실패: participant={}, track={}, code={}",
                                    action, participantName, trackSid, response.code());
                            throw new RuntimeException("트랙 " + action + " API 호출 실패: " + response.code());
                        }

                        log.info("✅ [LiveKitService] 트랙 {} 성공: participant={}, track={}", action, participantName, trackSid);

                    } catch (java.io.IOException e) {
                        log.error("❌ [LiveKitService] 트랙 {} 네트워크 오류: participant={}, track={}", action, participantName, trackSid, e);
                        throw new RuntimeException("네트워크 오류로 " + action + " 실패", e);
                    }
                }

                log.info("✅ [LiveKitService] 참가자 {} {} {} 완료", participantName, trackType, action);

            } catch (Exception e) {
                failureList.add(participantName);
                log.error("❌ [LiveKitService] 참가자 {} {} 실패: {}", participantName, action, e.getMessage());
            }
        }

        if (!failureList.isEmpty()) {
            String errorMessage = String.format("일부 참가자 %s %s에 실패했습니다. 실패한 참가자: %s", trackType, action, failureList);
            log.error("❌ [LiveKitService] {}", errorMessage);
            throw new RuntimeException(errorMessage);
        }

        log.info("🎉 [LiveKitService] {} {} 전체 완료: room={}", trackType, action, roomCode);
    }

}
