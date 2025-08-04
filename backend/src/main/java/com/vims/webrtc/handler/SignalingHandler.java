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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class SignalingHandler extends TextWebSocketHandler {

    private static final Logger log  = LoggerFactory.getLogger(SignalingHandler.class);
    private static final Gson   gson = new GsonBuilder().create();

    private final RoomSessionService roomSessionService;
    private final UserSessionService userSessionService;

    /* 하트비트 */
    private final ConcurrentMap<String, Long> lastHeartbeat = new ConcurrentHashMap<>();
    /* ICE 후보 버퍼 */
    private final ConcurrentMap<String, List<IceCandidate>> pending = new ConcurrentHashMap<>();

    @Autowired
    private KurentoClient kurento;

    public SignalingHandler(RoomSessionService roomSessionService,
                            UserSessionService userSessionService) {
        this.roomSessionService = roomSessionService;
        this.userSessionService = userSessionService;
    }

    /* ───────────────────────────────────────── afterConnect ── */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        log.info("새 WebSocket 연결: {}", session.getId());
        lastHeartbeat.put(session.getId(), System.currentTimeMillis());

        try {
            JsonObject msg = new JsonObject();
            msg.addProperty("type", "connected");
            msg.addProperty("sessionId", session.getId());
            session.sendMessage(new TextMessage(gson.toJson(msg)));
        } catch (IOException e) { log.error("환영 메시지 전송 실패", e); }
    }

    /* ───────────────────────────────────────── handleMessage ─ */
    @Override
    protected void handleTextMessage(WebSocketSession session,
                                     TextMessage message) throws Exception {

        final JsonObject json;
        final String     type;
        try {
            json = gson.fromJson(message.getPayload(), JsonObject.class);
            type = json.get("type").getAsString();
        } catch (Exception e) {
            sendErrorMessage(session,"잘못된 메시지 형식입니다."); return;
        }

        lastHeartbeat.put(session.getId(), System.currentTimeMillis());
        log.debug("수신: {} from {}", type, session.getId());

        switch (type) {
            case "ping"            -> handlePing(session);
            case "joinRoom"        -> joinRoom(session, json);
            case "publishVideo"    -> publishVideo(session, json);
            case "receiveVideoFrom"-> receiveVideoFrom(session, json);
            case "onIceCandidate"  -> onIceCandidate(session, json);
            case "leaveRoom"       -> leaveRoom(session);
            default                -> log.warn("알 수 없는 타입: {}", type);
        }
    }

    private void handlePing(WebSocketSession s) throws IOException {
        JsonObject pong = new JsonObject();
        pong.addProperty("type","pong");
        pong.addProperty("timestamp",System.currentTimeMillis());
        s.sendMessage(new TextMessage(gson.toJson(pong)));
    }

    /* ───────────────────────────────────────── joinRoom ────── */
    private void joinRoom(WebSocketSession session, JsonObject json) throws Exception {
        if (kurento == null) { sendErrorMessage(session,"미디어 서버 오류"); return; }

        Long   uid  = (Long)  session.getAttributes().get("userId");
        String name = (String) session.getAttributes().get("userName");
        if (uid == null || name == null) { sendErrorMessage(session,"인증 필요"); return; }

        String roomCode = json.get("room").getAsString();
        log.info("{} 가 방 {} 참가 시도", name, roomCode);

        UserSession old = userSessionService.getUserSession(session.getId());
        if (old != null) leaveRoom(session);

        UserSession user = new UserSession(session.getId(), name, session);
        user.setUserId(uid);
        user.setRoomCode(roomCode);
        userSessionService.addUserSession(session.getId(), user);

        Room room = roomSessionService.getRoom(roomCode);
        if (room == null) {
            MediaPipeline p = kurento.createMediaPipeline();
            room = new Room(roomCode, p);
            roomSessionService.addRoom(roomCode, room);
        }

        room.join(user);

        JsonObject res = new JsonObject();
        res.addProperty("type","joinedRoom");
        res.addProperty("room",roomCode);
        res.addProperty("userName",name);
        session.sendMessage(new TextMessage(gson.toJson(res)));
    }

    /* ───────────────────────────────────────── publishVideo ─ */
    private void publishVideo(WebSocketSession session, JsonObject msg) throws Exception {

        UserSession user = userSessionService.getUserSession(session.getId());
        if (user == null || user.getRoomCode() == null) return;

        Room room = roomSessionService.getRoom(user.getRoomCode());
        if (room == null) { sendErrorMessage(session,"방 없음"); return; }

        try {
            user.setPublishingReady(false);
            if (user.getOutgoingMedia()!=null) user.getOutgoingMedia().release();

            WebRtcEndpoint out = new WebRtcEndpoint.Builder(room.getPipeline()).build();
            user.setOutgoingMedia(out);

            out.addIceCandidateFoundListener(ev ->
                    sendIce(user, user.getUserName(), ev.getCandidate()));

            /* pending 후보 flush */
            flushPending(session.getId(), user.getUserName(), out);

            out.addIceGatheringDoneListener(ev -> {
                user.setPublishingReady(true);
                try { notifyVideoAvailable(user, room); }
                catch (Exception ex) { log.error("videoAvailable 실패",ex); }
            });

            String offer  = msg.get("sdpOffer").getAsString();
            String answer = out.processOffer(offer);
            out.gatherCandidates();

            JsonObject res = new JsonObject();
            res.addProperty("type","publishVideoAnswer");
            res.addProperty("sdpAnswer",answer);
            session.sendMessage(new TextMessage(gson.toJson(res)));
        } catch (Exception e) {
            log.error("publishVideo 오류",e);
            sendErrorMessage(session,"발행 실패");
        }
    }

    /* ───────────────────────────────────────── receiveVideo ─ */
    private void receiveVideoFrom(WebSocketSession session,
                                  JsonObject json) throws Exception {

        UserSession rcvr = userSessionService.getUserSession(session.getId());
        if (rcvr == null || rcvr.getRoomCode() == null) return;

        Room room = roomSessionService.getRoom(rcvr.getRoomCode());
        if (room == null) return;

        String senderName = json.get("sender").getAsString();
        String offer      = json.get("sdpOffer").getAsString();

        UserSession snd = room.getParticipants().get(senderName);
        if (snd == null || snd.getOutgoingMedia()==null || !snd.isPublishingReady()) {
            JsonObject notReady = new JsonObject();
            notReady.addProperty("type","videoNotReady");
            notReady.addProperty("name",senderName);
            session.sendMessage(new TextMessage(gson.toJson(notReady)));
            return;
        }

        WebRtcEndpoint old = rcvr.getIncomingMedia().remove(senderName);
        if (old!=null) old.release();

        WebRtcEndpoint in = new WebRtcEndpoint.Builder(room.getPipeline()).build();
        rcvr.getIncomingMedia().put(senderName,in);

        in.addIceCandidateFoundListener(ev ->
                sendIce(rcvr, senderName, ev.getCandidate()));

        /* pending 후보 flush */
        flushPending(session.getId(), senderName, in);

        snd.getOutgoingMedia().connect(in);

        String answer = in.processOffer(offer);
        in.gatherCandidates();

        JsonObject res = new JsonObject();
        res.addProperty("type","receiveVideoAnswer");
        res.addProperty("name",senderName);
        res.addProperty("sdpAnswer",answer);
        session.sendMessage(new TextMessage(gson.toJson(res)));
    }

    /* ───────────────────────────────────────── onIceCandidate ─ */
    private void onIceCandidate(WebSocketSession session, JsonObject json) {
        UserSession user = userSessionService.getUserSession(session.getId());
        if (user == null) return;

        String name = json.get("name").getAsString();
        JsonObject c = json.get("candidate").getAsJsonObject();

        IceCandidate cand = new IceCandidate(
                c.get("candidate").getAsString(),
                c.get("sdpMid").getAsString(),
                c.get("sdpMLineIndex").getAsInt());

        WebRtcEndpoint ep = user.getUserName().equals(name)
                ? user.getOutgoingMedia()
                : user.getIncomingMedia().get(name);

        if (ep != null) {
            ep.addIceCandidate(cand);
        } else {   /* 엔드포인트 아직 없으면 버퍼에 저장 */
            String key = session.getId() + "|" + name;
            pending.computeIfAbsent(key, k -> new ArrayList<>()).add(cand);
        }
    }

    /* ───────────────────────────────────────── helper ──────── */
    private void flushPending(String sessionId,String owner,WebRtcEndpoint ep){
        String key = sessionId + "|" + owner;
        List<IceCandidate> list = pending.remove(key);
        if (list!=null) list.forEach(ep::addIceCandidate);
    }

    private void sendIce(UserSession target, String ownerName, IceCandidate cand){
        try{
            if(target.getWebSocketSession().isOpen()){
                JsonObject msg = new JsonObject();
                msg.addProperty("type","iceCandidate");
                msg.addProperty("name",ownerName);
                msg.add("candidate",JsonUtils.toJsonObject(cand));
                target.sendMessage(new TextMessage(gson.toJson(msg)));
            }
        }catch(Exception e){ log.error("ICE 전송 오류",e); }
    }

    private void notifyVideoAvailable(UserSession pub, Room room) throws Exception {
        JsonObject m = new JsonObject();
        m.addProperty("type","videoAvailable");
        m.addProperty("name",pub.getUserName());

        for(UserSession p : room.getParticipants().values()){
            if(!p.getUserName().equals(pub.getUserName()))
                p.sendMessage(new TextMessage(gson.toJson(m)));
        }
    }

    /* ───────────────────────────────────────── leaveRoom / close ─ */
    private void leaveRoom(WebSocketSession session) throws Exception {
        UserSession u = userSessionService.getUserSession(session.getId());
        if (u==null || u.getRoomCode()==null) return;

        Room room = roomSessionService.getRoom(u.getRoomCode());
        if (room!=null){
            room.leave(u);
            if(room.getParticipants().isEmpty()){
                roomSessionService.removeRoom(u.getRoomCode());
                room.getPipeline().release();
            }
        }
        userSessionService.removeUserSession(session.getId());
        lastHeartbeat.remove(session.getId());
    }

    private void sendErrorMessage(WebSocketSession s, String msg){
        try{
            if(s.isOpen()){
                JsonObject e = new JsonObject();
                e.addProperty("type","error");
                e.addProperty("message",msg);
                s.sendMessage(new TextMessage(gson.toJson(e)));
            }
        }catch(IOException ex){ log.error("오류 메시지 전송 실패",ex); }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession s, CloseStatus st){
        try{ leaveRoom(s); }
        catch(Exception e){ log.error("close 처리 오류",e);}
    }
}