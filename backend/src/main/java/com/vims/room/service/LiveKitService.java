package com.vims.room.service;


import io.livekit.server.AccessToken;
import io.livekit.server.RoomJoin;
import io.livekit.server.RoomName;

import io.livekit.server.RoomAdmin;
import io.livekit.server.RoomCreate;
import io.livekit.server.CanPublishData;
import io.livekit.server.RoomRecord;
import io.livekit.server.RoomServiceClient;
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

    //여기있는 서비스는 우리 룸 서비스 아니고 라이브킷 API 서비스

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

            // ✅ 토큰 설정
            token.setName(participantName);
            token.setIdentity(participantName);
            
            // 호스트 권한 부여 (방 관리자 권한 포함)
            token.addGrants(
                new RoomJoin(true), 
                new RoomName(roomCode),
                new RoomAdmin(true),        // 방 관리자 권한 (필수)
                new RoomCreate(true),       // 방 생성 권한
                new CanPublishData(true),   // 채팅/데이터 발행 권한
                new RoomRecord(true)        // 녹화 시작/중지 권한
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
            
            // ✅ 토큰 설정
            token.setName("guest_"+participantName);
            token.setIdentity(participantName);

            // 게스트 권한 부여 (기본 참가 권한만)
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
     * LiveKit 세션(룸) 삭제 (모든 참가자 연결 해제)
     */
    public void deleteRoom(String roomCode) {
        try {
            log.info("🔍 [LiveKitService] Room 삭제 시작: {}", roomCode);
            log.info("🔍 [LiveKitService] RoomServiceClient 상태: {}", roomServiceClient != null ? "정상" : "NULL");
            
            // 방 삭제 요청
            log.info("🔍 [LiveKitService] RoomServiceClient.deleteRoom() 호출 전");
            roomServiceClient.deleteRoom(roomCode);
            log.info("🔍 [LiveKitService] RoomServiceClient.deleteRoom() 호출 완료");
            
            log.info("LiveKit Room 삭제 성공: {}", roomCode);
            
        } catch (Exception e) {
            String errorMessage = "LiveKit Room 삭제에 실패했습니다";
            String detailedMessage = e.getMessage();
            
            // HTTP 상태 코드별 상세한 에러 메시지 처리
            if (detailedMessage != null) {
                //이건 나중에 삭제해야함
                if (detailedMessage.contains("401") || detailedMessage.contains("Unauthorized")) {
                    errorMessage = "LiveKit API 인증에 실패했습니다. API 키와 시크릿을 확인해주세요.";
                    log.error("LiveKit Room 삭제 실패 - 인증 오류 (401): roomCode={}, error={}", roomCode, detailedMessage);
                } else if (detailedMessage.contains("403") || detailedMessage.contains("Forbidden")) {
                    errorMessage = "LiveKit API 권한이 없습니다. API 키의 권한을 확인해주세요.";
                    log.error("LiveKit Room 삭제 실패 - 권한 오류 (403): roomCode={}, error={}", roomCode, detailedMessage);
                } else if (detailedMessage.contains("404") || detailedMessage.contains("Not Found")) {
                    errorMessage = "삭제할 LiveKit Room을 찾을 수 없습니다: " + roomCode;
                    log.error("LiveKit Room 삭제 실패 - Room 없음 (404): roomCode={}, error={}", roomCode, detailedMessage);
                }//이건 나중에 삭제해야함 
                else if (detailedMessage.contains("500") || detailedMessage.contains("Internal Server Error")) {
                    errorMessage = "LiveKit 서버 내부 오류가 발생했습니다. 잠시 후 다시 시도해주세요.";
                    log.error("LiveKit Room 삭제 실패 - 서버 오류 (500): roomCode={}, error={}", roomCode, detailedMessage);
                }//이건 나중에 삭제해야함
                else if (detailedMessage.contains("Connection") || detailedMessage.contains("Timeout")) {
                    errorMessage = "LiveKit 서버에 연결할 수 없습니다. 서버 상태를 확인해주세요.";
                    log.error("LiveKit Room 삭제 실패 - 연결 오류: roomCode={}, error={}", roomCode, detailedMessage);
                }//이건 나중에 삭제해야함
                else {
                    log.error("LiveKit Room 삭제 실패 - 기타 오류: roomCode={}, error={}", roomCode, detailedMessage);
                }
            } else {
                log.error("LiveKit Room 삭제 실패 - 알 수 없는 오류: roomCode={}", roomCode, e);
            }
            
            throw new RuntimeException(errorMessage, e);
        }
    }

    /**
     * LiveKit 참가자 내쫓기
     */
    public void kickOut(String roomCode, List<String> participantNames) {
        log.info("🔍 [LiveKitService] 참가자 내쫓기 시작: roomCode={}, participants={}", roomCode, participantNames);
        log.info("🔍 [LiveKitService] RoomServiceClient 상태: {}", roomServiceClient != null ? "정상" : "NULL");

        if (participantNames == null || participantNames.isEmpty()) {
            log.warn("내쫓을 참가자 목록이 비어있습니다: roomCode={}", roomCode);
            return;
        }

        List<String> failureList = new ArrayList<>();

        for (String participantName : participantNames) {
            try {
                log.info("🔍 [LiveKitService] 참가자 내쫓기 시도: {}", participantName);
                // 참가자 내쫓기 요청
                log.info("🔍 [LiveKitService] RoomServiceClient.removeParticipant() 호출 전");
                roomServiceClient.removeParticipant(roomCode, participantName);
                log.info("🔍 [LiveKitService] RoomServiceClient.removeParticipant() 호출 완료");
                log.info("참가자 내쫓기 성공: {}", participantName);
            } catch (Exception e) {
                failureList.add(participantName);
                log.error("참가자 내쫓기 실패: {}, error: {}", participantName, e.getMessage());
            }
        }

        // 실패한 참가자가 있으면 예외 발생
        if (!failureList.isEmpty()) {
            String errorMessage = String.format("일부 참가자 내쫓기에 실패했습니다. 실패한 참가자: %s", failureList);
            throw new RuntimeException(errorMessage);
        }
    }

    /**
     * LiveKit 참가자 오디오 음소거 (MutePublishedTrack API 직접 호출) - 프론트에서 참가자의 오디오 트랙 정보(sid)를 받아서 음소거
     */
    public void ForceMute(String roomCode, List<String> participantNames, List<String> trackSids) {
        if (participantNames == null || participantNames.isEmpty()) {
            log.warn("음소거할 참가자 목록이 비어있습니다: roomCode={}", roomCode);
            return;
        }

        if (trackSids == null || trackSids.isEmpty()) {
            log.warn("음소거할 트랙 SID 목록이 비어있습니다: roomCode={}", roomCode);
            return;
        }

        List<String> failureList = new ArrayList<>();

        for (String participantName : participantNames) {
            try {
                // 각 트랙 SID에 대해 MutePublishedTrack API 호출
                for (String trackSid : trackSids) {
                    roomServiceClient.mutePublishedTrack(roomCode, participantName, trackSid, true);
                }
            } catch (Exception e) {
                failureList.add(participantName);
                log.error("참가자 음소거 실패: {}, error: {}", participantName, e.getMessage());
            }
        }

        if (!failureList.isEmpty()) {
            String errorMessage = String.format("일부 참가자 음소거에 실패했습니다. 실패한 참가자: %s", failureList);
            throw new RuntimeException(errorMessage);
        }
    }

    /**
     * LiveKit 참가자 오디오 음소거 (MutePublishedTrack API 직접 호출) - 프론트에서 참가자의 오디오 트랙 정보(sid)를 받아서 음소거
     */
    public void ForceUnMute(String roomCode, List<String> participantNames, List<String> trackSids) {
        if (participantNames == null || participantNames.isEmpty()) {
            log.warn("참가자 목록이 비어있습니다: roomCode={}", roomCode);
            return;
        }

        if (trackSids == null || trackSids.isEmpty()) {
            log.warn("트랙 SID 목록이 비어있습니다: roomCode={}", roomCode);
            return;
        }

        List<String> failureList = new ArrayList<>();

        for (String participantName : participantNames) {
            try {
                // 각 트랙 SID에 대해 MutePublishedTrack API 호출
                for (String trackSid : trackSids) {
                    roomServiceClient.mutePublishedTrack(roomCode, participantName, trackSid, false);
                }
            } catch (Exception e) {
                failureList.add(participantName);
                log.error("참가자 음성 켜기 실패: {}, error: {}", participantName, e.getMessage());
            }
        }

        if (!failureList.isEmpty()) {
            String errorMessage = String.format("일부 참가자 음성 켜기에 실패했습니다. 실패한 참가자: %s", failureList);
            throw new RuntimeException(errorMessage);
        }
    }

}
