package com.vims.webrtc.domain;

import org.kurento.client.MediaPipeline;
import org.springframework.web.socket.TextMessage;
import com.google.gson.JsonObject;
import com.google.gson.Gson;

import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.Collection;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Room implements Closeable {
    private static final Logger log = LoggerFactory.getLogger(Room.class);
    private static final Gson gson = new Gson();

    private final String name;
    private final MediaPipeline pipeline;
    private final ConcurrentMap<String, UserSession> participants = new ConcurrentHashMap<>();

    public Room(String name, MediaPipeline pipeline) {
        this.name = name;
        this.pipeline = pipeline;
        log.info("방 {} 생성", name);
    }
    public synchronized void join(UserSession newcomer) throws Exception {
        String userName = newcomer.getUserName();

        /* ① 이미 같은 이름이 있으면 과감히 '강제 제거' */
        if (participants.containsKey(userName)) {
            UserSession old = participants.remove(userName);
            log.warn("중복 세션 감지 → 이전 세션 정리: {}", userName);

            try { old.close(); }                   // WebRtcEndpoint·파이프라인 해제
            catch (Exception ignored) {}
            try { old.getWebSocketSession().close(); }
            catch (Exception ignored) {}
        }

        /* ② 새 세션을 등록 */
        participants.put(userName, newcomer);
        log.info("사용자 {} 방 {} 참가 (총 {}명)", userName, name, participants.size());

        /* ③ 기존 참가자들에게 새 참가자 알림 */
        JsonObject arrived = new JsonObject();
        arrived.addProperty("type", "newParticipantArrived");
        arrived.addProperty("name", userName);

        for (UserSession p : participants.values()) {
            if (!p.getUserName().equals(userName)) {
                try {
                    p.sendMessage(new TextMessage(gson.toJson(arrived)));
                } catch (Exception e) {
                    log.error("새 참가자 알림 전송 실패: {}", e.getMessage());
                }
            }
        }

        /* ④ 새 참가자에게 기존 참가자들 정보 전송 (비디오 상태 포함) */
        for (UserSession p : participants.values()) {
            if (!p.getUserName().equals(userName)) {
                JsonObject existing = new JsonObject();
                existing.addProperty("type", "existingParticipant");
                existing.addProperty("name", p.getUserName());

                // 디버깅 로그 추가
                boolean hasOutgoingMedia = p.getOutgoingMedia() != null;
                log.info("🔍 [JOIN] 기존 참가자 {} outgoingMedia 존재: {}", p.getUserName(), hasOutgoingMedia);

                if (hasOutgoingMedia) {
                    existing.addProperty("hasVideo", true);
                    log.info("🔍 [JOIN] {} → {} hasVideo:true 전송", p.getUserName(), userName);
                } else {
                    log.info("🔍 [JOIN] {} → {} hasVideo 없음", p.getUserName(), userName);
                }

                // 전송될 JSON 내용 로그
                log.info("🔍 [JOIN] 전송 메시지: {}", gson.toJson(existing));

                try {
                    newcomer.sendMessage(new TextMessage(gson.toJson(existing)));
                } catch (Exception e) {
                    log.error("기존 참가자 정보 전송 실패: {}", e.getMessage());
                }
            }
        }

    }



    public synchronized void leave(UserSession user) throws Exception {
        String userName = user.getUserName();
        UserSession removedUser = participants.remove(userName);

        if (removedUser != null) {
            log.info("사용자 {}가 방 {}를 떠남 ({}명 남음)", userName, name, participants.size());

            // 사용자 리소스 정리
            try {
                user.close();
            } catch (Exception e) {
                log.error("사용자 리소스 정리 중 오류: {}", e.getMessage());
            }

            // 다른 참가자들에게 퇴장 알림
            JsonObject participantLeftMessage = new JsonObject();
            participantLeftMessage.addProperty("type", "participantLeft");
            participantLeftMessage.addProperty("name", userName);

            for (UserSession participant : participants.values()) {
                try {
                    participant.sendMessage(new TextMessage(gson.toJson(participantLeftMessage)));
                } catch (Exception e) {
                    log.error("퇴장 알림 전송 실패: {}", e.getMessage());
                }
            }
        }
    }

    @Override
    public synchronized void close() throws IOException {
        log.info("방 {} 종료 시작", name);

        // 모든 참가자 정리
        for (UserSession user : participants.values()) {
            try {
                user.close();
            } catch (Exception e) {
                log.error("사용자 정리 중 오류: {}", e.getMessage());
            }
        }
        participants.clear();

        // 파이프라인 해제
        if (pipeline != null) {
            pipeline.release();
            log.info("방 {} 파이프라인 해제 완료", name);
        }
    }

    // Getters
    public String getName() { return name; }
    public MediaPipeline getPipeline() { return pipeline; }
    public ConcurrentMap<String, UserSession> getParticipants() { return participants; }
}
