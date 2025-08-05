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
    private final ConcurrentMap<String, Long> lastHeartbeat = new ConcurrentHashMap<>();

    @Autowired
    private KurentoClient kurento;

    public SignalingHandler(RoomSessionService roomSessionService, UserSessionService userSessionService) {
        this.roomSessionService = roomSessionService;
        this.userSessionService = userSessionService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        lastHeartbeat.put(session.getId(), System.currentTimeMillis());
        try {
            JsonObject welcomeMessage = new JsonObject();
            welcomeMessage.addProperty("type", "connected");
            welcomeMessage.addProperty("sessionId", session.getId());
            session.sendMessage(new TextMessage(gson.toJson(welcomeMessage)));
        } catch (IOException e) {
            log.warn("환영 메시지 전송 실패: {}", e.getMessage());
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            log.info("[WS: {}] 수신: {} ", session.getId(), message.getPayload());
            JsonObject json = gson.fromJson(message.getPayload(), JsonObject.class);
            String type = json.get("type").getAsString();
            lastHeartbeat.put(session.getId(), System.currentTimeMillis());
            switch (type) {
                case "ping": handlePing(session); break;
                case "joinRoom": joinRoom(session, json); break;
                case "publishVideo": publishVideo(session, json); break;
                case "receiveVideoFrom": receiveVideoFrom(session, json); break;
                case "onIceCandidate": onIceCandidate(session, json); break;
                case "leaveRoom": leaveRoom(session); break;
                default:
                    log.warn("[{}] 수신: 알 수 없는 타입: {}", session.getId(), type);
            }
        } catch (Exception e) {
            log.error("[{}] 시그널링 처리 오류: {}", session.getId(), e.getMessage(), e);
            sendErrorMessage(session, "메시지 처리 중 오류: " + e.getMessage());
        }
    }

    private void handlePing(WebSocketSession session) {
        try {
            JsonObject pong = new JsonObject();
            pong.addProperty("type", "pong");
            pong.addProperty("timestamp", System.currentTimeMillis());
            sendSafe(session, gson.toJson(pong));
        } catch (Exception ignore) {}
    }

    private void joinRoom(WebSocketSession session, JsonObject json) {
        Long userId = (Long) session.getAttributes().get("userId");
        String userName = (String) session.getAttributes().get("userName");
        String roomCode = json.get("room").getAsString();

        if (userId == null || userName == null) {
            sendErrorMessage(session, "인증 필요");
            return;
        }

        UserSession user = new UserSession(session.getId(), userName, session);
        user.setUserId(userId);
        user.setRoomCode(roomCode);
        userSessionService.addUserSession(session.getId(), user);

        Room room = roomSessionService.getRoom(roomCode);
        if (room == null) {
            try {
                MediaPipeline pipeline = kurento.createMediaPipeline();
                room = new Room(roomCode, pipeline);
                roomSessionService.addRoom(roomCode, room);
                log.info("[ROOM:{}] 미디어 파이프라인 생성 (host:{})", roomCode, userName);
            } catch (Exception e) {
                sendErrorMessage(session, "미디어 서버 연결 실패: " + e.getMessage());
                userSessionService.removeUserSession(session.getId());
                return;
            }
        }

        try {
            room.join(user);
            log.info("[ROOM:{}] 참가: {} (참석자 수: {})", roomCode, userName, room.getParticipants().size());

            JsonObject response = new JsonObject();
            response.addProperty("type", "joinedRoom");
            response.addProperty("room", roomCode);
            response.addProperty("userName", userName);
            sendSafe(session, gson.toJson(response));

        } catch (Exception e) {
            sendErrorMessage(session, "방 참가 실패: " + e.getMessage());
            log.error("joinRoom error: {}", e.getMessage(), e);
            userSessionService.removeUserSession(session.getId());
        }
    }

    private void publishVideo(WebSocketSession session, JsonObject msg) {
        UserSession user = userSessionService.getUserSession(session.getId());
        Room room = user == null ? null : roomSessionService.getRoom(user.getRoomCode());
        if (user == null || room == null) { return; }

        try {
            if (user.getOutgoingMedia() != null) user.getOutgoingMedia().release();
            WebRtcEndpoint outgoing = new WebRtcEndpoint.Builder(room.getPipeline()).build();
            user.setOutgoingMedia(outgoing);

            // ✅ 안전한 이벤트 리스너만 사용
            outgoing.addIceCandidateFoundListener(event -> {
                try {
                    if (user.getWebSocketSession().isOpen()) {
                        JsonObject iceMsg = new JsonObject();
                        iceMsg.addProperty("type", "iceCandidate");
                        iceMsg.addProperty("name", user.getUserName());
                        iceMsg.add("candidate", JsonUtils.toJsonObject(event.getCandidate()));
                        user.sendMessage(new TextMessage(gson.toJson(iceMsg)));
                    }
                } catch (Exception ex) {
                    log.warn("[{}] ICE 후보 전송 실패: {}", user.getUserName(), ex.getMessage());
                }
            });

            // ❌ 호환성 문제가 있는 리스너 제거
            // outgoing.addOnIceGatheringDoneListener(...);
            // outgoing.addErrorListener(...);

            String sdpOffer = msg.get("sdpOffer").getAsString();
            String sdpAnswer = outgoing.processOffer(sdpOffer);
            outgoing.gatherCandidates();

            JsonObject response = new JsonObject();
            response.addProperty("type", "publishVideoAnswer");
            response.addProperty("sdpAnswer", sdpAnswer);
            sendSafe(session, gson.toJson(response));

            log.info("[{}] 비디오 발행 완료", user.getUserName());
            notifyVideoAvailable(user, room);

        } catch (Exception e) {
            log.error("[{}] 비디오 발행 오류: {}", user.getUserName(), e.getMessage());
            sendErrorMessage(session, "비디오 발행 실패: " + e.getMessage());
        }
    }

    private void receiveVideoFrom(WebSocketSession session, JsonObject msg) {
        UserSession user = userSessionService.getUserSession(session.getId());
        if (user == null || user.getRoomCode() == null) return;

        Room room = roomSessionService.getRoom(user.getRoomCode());
        String senderName = msg.get("sender").getAsString();
        String sdpOffer = msg.get("sdpOffer").getAsString();

        UserSession sender = room.getParticipants().get(senderName);
        if (sender == null || sender.getOutgoingMedia() == null) {
            JsonObject response = new JsonObject();
            response.addProperty("type", "videoNotReady");
            response.addProperty("name", senderName);
            sendSafe(session, gson.toJson(response));
            return;
        }

        try {
            if (user.getIncomingMedia().containsKey(senderName)) {
                WebRtcEndpoint old = user.getIncomingMedia().get(senderName);
                old.release();
                user.getIncomingMedia().remove(senderName);
            }

            WebRtcEndpoint incoming = new WebRtcEndpoint.Builder(room.getPipeline()).build();
            user.getIncomingMedia().put(senderName, incoming);

            // ✅ 안전한 이벤트 리스너만 사용
            incoming.addIceCandidateFoundListener(event -> {
                try {
                    JsonObject iceMsg = new JsonObject();
                    iceMsg.addProperty("type", "iceCandidate");
                    iceMsg.addProperty("name", senderName);
                    iceMsg.add("candidate", JsonUtils.toJsonObject(event.getCandidate()));
                    user.sendMessage(new TextMessage(gson.toJson(iceMsg)));
                } catch (Exception ex) {
                    log.warn("[{}→{}] ICE 후보 전송 실패: {}", senderName, user.getUserName(), ex.getMessage());
                }
            });

            // ❌ 호환성 문제가 있는 리스너 제거
            // incoming.addOnIceGatheringDoneListener(...);
            // incoming.addErrorListener(...);

            sender.getOutgoingMedia().connect(incoming);
            log.info("[{}→{}] Pipeline 연결 성공", senderName, user.getUserName());

            String sdpAnswer = incoming.processOffer(sdpOffer);
            incoming.gatherCandidates();

            JsonObject response = new JsonObject();
            response.addProperty("type", "receiveVideoAnswer");
            response.addProperty("name", senderName);
            response.addProperty("sdpAnswer", sdpAnswer);
            sendSafe(session, gson.toJson(response));

            log.info("[{}→{}] 비디오 수신 설정 완료", senderName, user.getUserName());

        } catch (Exception e) {
            log.error("[{}→{}] 비디오 수신 오류: {}", senderName, user.getUserName(), e.getMessage());
            sendErrorMessage(session, "비디오 수신 실패: " + e.getMessage());
        }
    }

    private void onIceCandidate(WebSocketSession session, JsonObject msg) {
        UserSession user = userSessionService.getUserSession(session.getId());
        if (user == null) return;

        try {
            String name = msg.get("name").getAsString();
            JsonObject c = msg.get("candidate").getAsJsonObject();

            IceCandidate candidate = new IceCandidate(
                    c.get("candidate").getAsString(),
                    c.get("sdpMid").getAsString(),
                    c.get("sdpMLineIndex").getAsInt()
            );

            if (user.getUserName().equals(name)) {
                if (user.getOutgoingMedia() != null) {
                    user.getOutgoingMedia().addIceCandidate(candidate);
                }
            } else {
                WebRtcEndpoint incoming = user.getIncomingMedia().get(name);
                if (incoming != null) {
                    incoming.addIceCandidate(candidate);
                }
            }
        } catch (Exception e) {
            log.warn("[ICE] 후보 처리 오류: {}", e.getMessage());
        }
    }

    private void notifyVideoAvailable(UserSession publisher, Room room) {
        JsonObject msg = new JsonObject();
        msg.addProperty("type", "videoAvailable");
        msg.addProperty("name", publisher.getUserName());
        for (UserSession participant : room.getParticipants().values()) {
            if (!participant.getUserName().equals(publisher.getUserName())) {
                sendSafe(participant.getWebSocketSession(), gson.toJson(msg));
            }
        }
    }

    private void leaveRoom(WebSocketSession session) throws Exception {
        UserSession user = userSessionService.getUserSession(session.getId());
        if (user != null && user.getRoomCode() != null) {
            Room room = roomSessionService.getRoom(user.getRoomCode());
            if (room != null) {
                room.leave(user);
                if (room.getParticipants().isEmpty()) {
                    roomSessionService.removeRoom(user.getRoomCode());
                    room.close();
                    log.info("[ROOM:{}] 빈 방 삭제", user.getRoomCode());
                }
            }
            userSessionService.removeUserSession(session.getId());
            log.info("[ROOM:{}] {} 퇴장", user.getRoomCode(), user.getUserName());
        }
        lastHeartbeat.remove(session.getId());
    }

    private void sendErrorMessage(WebSocketSession session, String message) {
        JsonObject errorResponse = new JsonObject();
        errorResponse.addProperty("type", "error");
        errorResponse.addProperty("message", message);
        sendSafe(session, gson.toJson(errorResponse));
    }

    private void sendSafe(WebSocketSession session, String msg) {
        synchronized (session) {
            try {
                if (session.isOpen()) session.sendMessage(new TextMessage(msg));
            } catch (Exception e) {
                log.warn("메시지 전송 실패: {}", e.getMessage());
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        try {
            leaveRoom(session);
        } catch (Exception e) {
            log.error("연결 종료 처리 중 오류: {}", e.getMessage());
        }
    }
}
