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

    public synchronized void join(UserSession newParticipant) throws Exception {
        String userName = newParticipant.getUserName();

        // 중복 참가 방지
        if (participants.containsKey(userName)) {
            log.warn("이미 참가한 사용자: {}", userName);
            return;
        }

        participants.put(userName, newParticipant);
        log.info("사용자 {}가 방 {}에 참가 (총 {}명)", userName, name, participants.size());

        // 기존 참가자들에게 새 참가자 알림
        JsonObject newParticipantMessage = new JsonObject();
        newParticipantMessage.addProperty("type", "newParticipantArrived");
        newParticipantMessage.addProperty("name", userName);

        for (UserSession participant : participants.values()) {
            if (!participant.getUserName().equals(userName)) {
                try {
                    participant.sendMessage(new TextMessage(gson.toJson(newParticipantMessage)));
                } catch (Exception e) {
                    log.error("새 참가자 알림 전송 실패: {}", e.getMessage());
                }
            }
        }

        // 새 참가자에게 기존 참가자 목록 전송
        for (UserSession participant : participants.values()) {
            if (!participant.getUserName().equals(userName)) {
                JsonObject existingParticipantMessage = new JsonObject();
                existingParticipantMessage.addProperty("type", "existingParticipant");
                existingParticipantMessage.addProperty("name", participant.getUserName());

                try {
                    newParticipant.sendMessage(new TextMessage(gson.toJson(existingParticipantMessage)));
                } catch (Exception e) {
                    log.error("기존 참가자 알림 전송 실패: {}", e.getMessage());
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
