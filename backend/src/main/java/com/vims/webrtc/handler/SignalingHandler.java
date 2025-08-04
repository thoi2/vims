package com.vims.webrtc.handler;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.vims.webrtc.domain.Room;
import com.vims.webrtc.domain.UserSession;
import com.vims.webrtc.service.RoomSessionService;
import com.vims.webrtc.service.UserSessionService;

import org.kurento.client.*;
import org.kurento.jsonrpc.JsonUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class SignalingHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(SignalingHandler.class);
    private static final Gson gson = new GsonBuilder().create();

    private final RoomSessionService roomSessionService;
    private final UserSessionService userSessionService;

    // 하트비트 관리를 위한 맵
    private final ConcurrentMap<String, Long> lastHeartbeat = new ConcurrentHashMap<>();

    @Autowired
    private KurentoClient kurento;

    public SignalingHandler(RoomSessionService roomSessionService, UserSessionService userSessionService) {
        this.roomSessionService = roomSessionService;
        this.userSessionService = userSessionService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        log.info("새 WebSocket 연결: {}", session.getId());

        // 하트비트 초기화
        lastHeartbeat.put(session.getId(), System.currentTimeMillis());

        // 연결 확인 메시지 전송
        try {
            JsonObject welcomeMessage = new JsonObject();
            welcomeMessage.addProperty("type", "connected");
            welcomeMessage.addProperty("sessionId", session.getId());
            session.sendMessage(new TextMessage(gson.toJson(welcomeMessage)));
        } catch (IOException e) {
            log.error("환영 메시지 전송 실패: {}", e.getMessage());
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        final JsonObject jsonMessage;
        final String messageType;

        try {
            jsonMessage = gson.fromJson(message.getPayload(), JsonObject.class);
            messageType = jsonMessage.get("type").getAsString();
        } catch (Exception e) {
            log.error("메시지 파싱 오류: {}", e.getMessage());
            sendErrorMessage(session, "잘못된 메시지 형식입니다.");
            return;
        }

        // 하트비트 업데이트
        lastHeartbeat.put(session.getId(), System.currentTimeMillis());

        log.debug("메시지 수신: {} from {}", messageType, session.getId());

        try {
            switch (messageType) {
                case "ping":
                    handlePing(session);
                    break;
                case "joinRoom":
                    joinRoom(session, jsonMessage);
                    break;
                case "publishVideo":
                    publishVideo(session, jsonMessage);
                    break;
                case "receiveVideoFrom":
                    receiveVideoFrom(session, jsonMessage);
                    break;
                case "onIceCandidate":
                    onIceCandidate(session, jsonMessage);
                    break;
                case "leaveRoom":
                    leaveRoom(session);
                    break;
                default:
                    log.warn("알 수 없는 메시지 타입: {}", messageType);
                    break;
            }
        } catch (Exception e) {
            log.error("메시지 처리 중 오류 ({}): {}", messageType, e.getMessage(), e);
            sendErrorMessage(session, "메시지 처리 중 오류가 발생했습니다: " + e.getMessage());
        }
    }

    private void handlePing(WebSocketSession session) throws IOException {
        JsonObject pongMessage = new JsonObject();
        pongMessage.addProperty("type", "pong");
        pongMessage.addProperty("timestamp", System.currentTimeMillis());
        session.sendMessage(new TextMessage(gson.toJson(pongMessage)));
    }

    private void joinRoom(WebSocketSession session, JsonObject jsonMessage) throws Exception {
        if (kurento == null) {
            log.error("KurentoClient가 초기화되지 않음");
            sendErrorMessage(session, "미디어 서버에 연결할 수 없습니다.");
            return;
        }

        // 인증 정보 확인
        Long userId = (Long) session.getAttributes().get("userId");
        String userName = (String) session.getAttributes().get("userName");

        if (userId == null || userName == null) {
            log.warn("인증되지 않은 사용자의 방 참가 시도: {}", session.getId());
            sendErrorMessage(session, "인증이 필요합니다.");
            return;
        }

        String roomCode = jsonMessage.get("room").getAsString();

        log.info("사용자 {}(ID: {})가 방 {} 참가 시도", userName, userId, roomCode);

        // 기존 세션 정리
        UserSession existingUser = userSessionService.getUserSession(session.getId());
        if (existingUser != null) {
            log.info("기존 세션 정리: {}", existingUser.getUserName());
            leaveRoom(session);
        }

        // 새 사용자 세션 생성
        UserSession user = new UserSession(session.getId(), userName, session);
        user.setUserId(userId);
        user.setRoomCode(roomCode);
        userSessionService.addUserSession(session.getId(), user);

        // 방 생성 또는 가져오기
        Room room = roomSessionService.getRoom(roomCode);
        if (room == null) {
            try {
                MediaPipeline pipeline = kurento.createMediaPipeline();
                room = new Room(roomCode, pipeline);
                roomSessionService.addRoom(roomCode, room);
                log.info("새 방 생성: {}", roomCode);
            } catch (Exception e) {
                log.error("MediaPipeline 생성 실패: {}", e.getMessage());
                userSessionService.removeUserSession(session.getId());
                sendErrorMessage(session, "방 생성에 실패했습니다.");
                return;
            }
        }

        // 방 참가
        try {
            room.join(user);
            log.info("사용자 {}가 방 {}에 참가 완료 (총 {}명)",
                    userName, roomCode, room.getParticipants().size());

            // 방 참가 성공 응답
            JsonObject response = new JsonObject();
            response.addProperty("type", "joinedRoom");
            response.addProperty("room", roomCode);
            response.addProperty("userName", userName);
            session.sendMessage(new TextMessage(gson.toJson(response)));

        } catch (Exception e) {
            log.error("방 참가 실패: {}", e.getMessage());
            userSessionService.removeUserSession(session.getId());
            sendErrorMessage(session, "방 참가에 실패했습니다.");
        }
    }

    private void publishVideo(WebSocketSession session, JsonObject jsonMessage) throws Exception {
        UserSession user = userSessionService.getUserSession(session.getId());
        if (user == null || user.getRoomCode() == null) {
            log.warn("유효하지 않은 사용자의 비디오 발행 시도");
            return;
        }

        String sdpOffer = jsonMessage.get("sdpOffer").getAsString();
        Room room = roomSessionService.getRoom(user.getRoomCode());
        if (room == null) {
            log.error("방을 찾을 수 없음: {}", user.getRoomCode());
            sendErrorMessage(session, "방을 찾을 수 없습니다.");
            return;
        }

        try {
            // 기존 outgoing media 정리
            if (user.getOutgoingMedia() != null) {
                user.getOutgoingMedia().release();
            }

            WebRtcEndpoint outgoingEndpoint = new WebRtcEndpoint.Builder(room.getPipeline()).build();
            user.setOutgoingMedia(outgoingEndpoint);

            // ICE 후보 리스너 설정
            outgoingEndpoint.addIceCandidateFoundListener(event -> {
                try {
                    if (user.getWebSocketSession().isOpen()) {
                        JsonObject iceCandidateMessage = new JsonObject();
                        iceCandidateMessage.addProperty("type", "iceCandidate");
                        iceCandidateMessage.addProperty("name", user.getUserName());
                        iceCandidateMessage.add("candidate", JsonUtils.toJsonObject(event.getCandidate()));
                        user.sendMessage(new TextMessage(gson.toJson(iceCandidateMessage)));
                    }
                } catch (Exception e) {
                    log.error("ICE 후보 전송 오류: {}", e.getMessage());
                }
            });

            // SDP 처리
            String sdpAnswer = outgoingEndpoint.processOffer(sdpOffer);
            outgoingEndpoint.gatherCandidates();

            // 응답 전송
            JsonObject response = new JsonObject();
            response.addProperty("type", "publishVideoAnswer");
            response.addProperty("sdpAnswer", sdpAnswer);
            session.sendMessage(new TextMessage(gson.toJson(response)));

            // 다른 참가자들에게 비디오 사용 가능 알림
            notifyVideoAvailable(user, room);

            log.info("사용자 {}의 비디오 발행 완료", user.getUserName());

        } catch (Exception e) {
            log.error("비디오 발행 오류: {}", e.getMessage(), e);
            sendErrorMessage(session, "비디오 발행에 실패했습니다.");
        }
    }

    private void receiveVideoFrom(WebSocketSession session, JsonObject jsonMessage) throws Exception {
        UserSession user = userSessionService.getUserSession(session.getId());
        if (user == null || user.getRoomCode() == null) {
            log.warn("유효하지 않은 사용자의 비디오 수신 시도");
            return;
        }

        String senderName = jsonMessage.get("sender").getAsString();
        String sdpOffer = jsonMessage.get("sdpOffer").getAsString();

        Room room = roomSessionService.getRoom(user.getRoomCode());
        if (room == null) {
            log.error("방을 찾을 수 없음: {}", user.getRoomCode());
            return;
        }

        UserSession sender = room.getParticipants().get(senderName);
        if (sender == null || sender.getOutgoingMedia() == null) {
            log.warn("발신자를 찾을 수 없거나 미디어가 준비되지 않음: {}", senderName);
            JsonObject response = new JsonObject();
            response.addProperty("type", "videoNotReady");
            response.addProperty("name", senderName);
            session.sendMessage(new TextMessage(gson.toJson(response)));
            return;
        }

        try {
            // 기존 incoming media 정리
            WebRtcEndpoint existingEndpoint = user.getIncomingMedia().get(senderName);
            if (existingEndpoint != null) {
                existingEndpoint.release();
                user.getIncomingMedia().remove(senderName);
            }

            WebRtcEndpoint incomingEndpoint = new WebRtcEndpoint.Builder(room.getPipeline()).build();
            user.getIncomingMedia().put(senderName, incomingEndpoint);

            // ICE 후보 리스너 설정
            incomingEndpoint.addIceCandidateFoundListener(event -> {
                try {
                    if (user.getWebSocketSession().isOpen()) {
                        JsonObject iceCandidateMessage = new JsonObject();
                        iceCandidateMessage.addProperty("type", "iceCandidate");
                        iceCandidateMessage.addProperty("name", senderName);
                        iceCandidateMessage.add("candidate", JsonUtils.toJsonObject(event.getCandidate()));
                        user.sendMessage(new TextMessage(gson.toJson(iceCandidateMessage)));
                    }
                } catch (Exception e) {
                    log.error("ICE 후보 전송 오류: {}", e.getMessage());
                }
            });

            // 미디어 연결
            sender.getOutgoingMedia().connect(incomingEndpoint);

            // SDP 처리
            String sdpAnswer = incomingEndpoint.processOffer(sdpOffer);
            incomingEndpoint.gatherCandidates();

            // 응답 전송
            JsonObject response = new JsonObject();
            response.addProperty("type", "receiveVideoAnswer");
            response.addProperty("name", senderName);
            response.addProperty("sdpAnswer", sdpAnswer);
            session.sendMessage(new TextMessage(gson.toJson(response)));

            log.info("사용자 {}가 {}로부터 비디오 수신 설정 완료", user.getUserName(), senderName);

        } catch (Exception e) {
            log.error("비디오 수신 설정 오류: {}", e.getMessage(), e);
            sendErrorMessage(session, "비디오 수신 설정에 실패했습니다.");
        }
    }

    private void onIceCandidate(WebSocketSession session, JsonObject jsonMessage) {
        UserSession user = userSessionService.getUserSession(session.getId());
        if (user == null) {
            log.warn("유효하지 않은 사용자의 ICE 후보");
            return;
        }

        try {
            String candidateName = jsonMessage.get("name").getAsString();
            JsonObject candidateJson = jsonMessage.get("candidate").getAsJsonObject();

            IceCandidate candidate = new IceCandidate(
                    candidateJson.get("candidate").getAsString(),
                    candidateJson.get("sdpMid").getAsString(),
                    candidateJson.get("sdpMLineIndex").getAsInt()
            );

            if (user.getUserName().equals(candidateName)) {
                // 자신의 ICE 후보
                if (user.getOutgoingMedia() != null) {
                    user.getOutgoingMedia().addIceCandidate(candidate);
                }
            } else {
                // 다른 참가자의 ICE 후보
                WebRtcEndpoint incomingEndpoint = user.getIncomingMedia().get(candidateName);
                if (incomingEndpoint != null) {
                    incomingEndpoint.addIceCandidate(candidate);
                }
            }
        } catch (Exception e) {
            log.error("ICE 후보 처리 오류: {}", e.getMessage());
        }
    }

    private void notifyVideoAvailable(UserSession publisher, Room room) throws Exception {
        JsonObject videoAvailableMessage = new JsonObject();
        videoAvailableMessage.addProperty("type", "videoAvailable");
        videoAvailableMessage.addProperty("name", publisher.getUserName());

        for (UserSession participant : room.getParticipants().values()) {
            if (!participant.getUserName().equals(publisher.getUserName())) {
                try {
                    participant.sendMessage(new TextMessage(gson.toJson(videoAvailableMessage)));
                } catch (Exception e) {
                    log.error("비디오 사용 가능 알림 전송 실패: {}", e.getMessage());
                }
            }
        }
    }

    private void leaveRoom(WebSocketSession session) throws Exception {
        UserSession user = userSessionService.getUserSession(session.getId());
        if (user != null && user.getRoomCode() != null) {
            Room room = roomSessionService.getRoom(user.getRoomCode());
            if (room != null) {
                try {
                    room.leave(user);
                    log.info("사용자 {}가 방 {}를 떠남", user.getUserName(), user.getRoomCode());

                    // 빈 방 정리
                    if (room.getParticipants().isEmpty()) {
                        roomSessionService.removeRoom(user.getRoomCode());
                        room.getPipeline().release();
                        log.info("빈 방 제거: {}", user.getRoomCode());
                    }
                } catch (Exception e) {
                    log.error("방 나가기 처리 중 오류: {}", e.getMessage());
                }
            }
            userSessionService.removeUserSession(session.getId());
        }

        // 하트비트 정리
        lastHeartbeat.remove(session.getId());
    }

    private void sendErrorMessage(WebSocketSession session, String message) {
        try {
            if (session.isOpen()) {
                JsonObject errorResponse = new JsonObject();
                errorResponse.addProperty("type", "error");
                errorResponse.addProperty("message", message);
                session.sendMessage(new TextMessage(gson.toJson(errorResponse)));
            }
        } catch (IOException e) {
            log.error("오류 메시지 전송 실패: {}", e.getMessage());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        try {
            log.info("WebSocket 연결 종료: {} - {}", session.getId(), status);
            leaveRoom(session);
        } catch (Exception e) {
            log.error("연결 종료 처리 중 오류: {}", e.getMessage());
        }
    }
}
