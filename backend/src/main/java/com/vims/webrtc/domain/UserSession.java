package com.vims.webrtc.domain;

import org.kurento.client.WebRtcEndpoint;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class UserSession implements Closeable {
    private final String sessionId;
    private final String userName;
    private final WebSocketSession webSocketSession;
    private String roomCode;
    private Long userId;
    private volatile boolean publishingReady = false;

    private WebRtcEndpoint outgoingMedia;
    private final ConcurrentMap<String, WebRtcEndpoint> incomingMedia = new ConcurrentHashMap<>();

    public UserSession(String sessionId, String userName, WebSocketSession session) {
        this.sessionId = sessionId;
        this.userName = userName;
        this.webSocketSession = session;
    }

    public synchronized void sendMessage(TextMessage message) throws Exception {
        if (webSocketSession != null && webSocketSession.isOpen()) {
            webSocketSession.sendMessage(message);
        }
    }

    @Override
    public void close() throws IOException {
        // WebRTC endpoints 정리
        if (outgoingMedia != null) {
            outgoingMedia.release();
            outgoingMedia = null;
        }

        for (WebRtcEndpoint endpoint : incomingMedia.values()) {
            if (endpoint != null) {
                endpoint.release();
            }
        }
        incomingMedia.clear();
    }

    // Getters and Setters
    public String getSessionId() { return sessionId; }
    public String getUserName() { return userName; }
    public WebSocketSession getWebSocketSession() { return webSocketSession; }
    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public WebRtcEndpoint getOutgoingMedia() { return outgoingMedia; }
    public void setOutgoingMedia(WebRtcEndpoint outgoingMedia) { this.outgoingMedia = outgoingMedia; }
    public ConcurrentMap<String, WebRtcEndpoint> getIncomingMedia() { return incomingMedia; }
    public boolean isPublishingReady() { return publishingReady; }
    public void setPublishingReady(boolean ready) {this.publishingReady = ready;}
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        UserSession that = (UserSession) obj;
        return sessionId.equals(that.sessionId);
    }

    @Override
    public int hashCode() {
        return sessionId.hashCode();
    }
}
