package com.vims.livekit.controller;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.vims.livekit.service.LiveKitEgressService;
import com.vims.livekit.service.RecordingProcessorService;

import io.livekit.server.AccessToken;
import io.livekit.server.RoomJoin;
import io.livekit.server.RoomName;
import io.livekit.server.WebhookReceiver;
import livekit.LivekitWebhook.WebhookEvent;

import lombok.RequiredArgsConstructor; 

@RestController
@RequiredArgsConstructor
public class LivekitController {

	@Value("${livekit.api.key}")
	private String LIVEKIT_API_KEY;

	@Value("${livekit.api.secret}")
	private String LIVEKIT_API_SECRET;

	private final RecordingProcessorService processorService;
	private final LiveKitEgressService egressService;

	/**
	 * @param params JSON object with roomName and participantName
	 * @return JSON object with the JWT token
	 */
	@PostMapping(value = "/token")
	public ResponseEntity<Map<String, String>> createToken(@RequestBody Map<String, String> params) {
		String roomName = params.get("roomName");
		String participantName = params.get("participantName");

		if (roomName == null || participantName == null) {
			return ResponseEntity.badRequest().body(Map.of("errorMessage", "roomName and participantName are required"));
		}
		System.out.println(LIVEKIT_API_KEY + " " + LIVEKIT_API_SECRET);
		AccessToken token = new AccessToken(LIVEKIT_API_KEY, LIVEKIT_API_SECRET);
		token.setName(participantName);
		token.setIdentity(participantName);
		token.addGrants(new RoomJoin(true), new RoomName(roomName));

		return ResponseEntity.ok(Map.of("token", token.toJwt()));
	}

	/** LiveKit Webhook (egress_ended 수신) */
    @PostMapping(value = "/livekit/webhook", consumes = "application/webhook+json")
    public ResponseEntity<String> receiveWebhook(
            @RequestHeader("Authorization") String authHeader,
            @RequestBody String body
    ) {
        WebhookReceiver webhookReceiver = new WebhookReceiver(LIVEKIT_API_KEY, LIVEKIT_API_SECRET);
        try {
            WebhookEvent event = webhookReceiver.receive(body, authHeader);
            // 이벤트 타입은 문자열로 제공됩니다. 예: "egress_ended"
            String type = event.getEvent();

            // egress 종료 이벤트만 처리
            if ("egress_ended".equals(type) && event.hasEgressInfo()) {
                var info = event.getEgressInfo();
                info.getFileResultsList().forEach(file -> {
                    String key = file.getFilename(); // 예: openvidu-call/recordings/.../xxx.mp4
                    // 웹훅 응답은 빠르게, 실제 처리는 비동기로
                    CompletableFuture.runAsync(() -> processorService.processRecording(key));
                });
            }
        } catch (Exception e) {
            System.err.println("Error validating webhook event: " + e.getMessage());
        }
        return ResponseEntity.ok("ok");
    }

	/** 녹화 시작(발화자 자동 포커스) */
    @PostMapping("/egress/start")
    public ResponseEntity<Map<String, String>> startRecording(@RequestBody Map<String, String> params) {
        String roomName = params.get("roomName");
        if (roomName == null) {
            return ResponseEntity.badRequest().body(Map.of("errorMessage", "roomName is required"));
        }
        String prefix = params.getOrDefault("filepathPrefix", "vims/" + roomName + "-" + System.currentTimeMillis() + ".mp4");
        String egressId = egressService.startRoomComposite(roomName, prefix);
        return ResponseEntity.ok(Map.of("egressId", egressId));
    }

    /** 녹화 중지 */
    @PostMapping("/egress/stop")
    public ResponseEntity<Map<String, String>> stopRecording(@RequestBody Map<String, String> params) {
        String egressId = params.get("egressId");
        if (egressId == null) {
            return ResponseEntity.badRequest().body(Map.of("errorMessage", "egressId is required"));
        }
        String stopped = egressService.stopEgress(egressId);
        return ResponseEntity.ok(Map.of("egressId", stopped, "stopped", "true"));
    }

}
