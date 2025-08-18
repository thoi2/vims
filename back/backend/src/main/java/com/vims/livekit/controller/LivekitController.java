package com.vims.livekit.controller;

import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;

import com.vims.livekit.service.LiveKitEgressService;
import com.vims.room.service.RecordingService;

import io.livekit.server.AccessToken;
import io.livekit.server.RoomJoin;
import io.livekit.server.RoomName;
import livekit.LivekitWebhook.WebhookEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/livekit")
@Slf4j
public class LivekitController {

	@Value("${livekit.api.key}")
	private String LIVEKIT_API_KEY;

	@Value("${livekit.api.secret}")
	private String LIVEKIT_API_SECRET;

	private final LiveKitEgressService egressService;
    private final RecordingService recordingService;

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

	/** 녹화 시작(발화자 자동 포커스) */
    @PostMapping("/egress/start")
    public ResponseEntity<Map<String, String>> startRecording(@RequestBody Map<String, String> params) {
        String roomIdStr = params.get("roomId");
        String roomCode = params.get("roomName");    // roomCode (Q3GSF4)
        String roomTitle = params.get("roomTitle");  // roomTitle (실제 방 제목)
        
        if (roomCode == null || roomIdStr == null) {
            return ResponseEntity.badRequest().body(Map.of("errorMessage", "roomId and roomName are required"));
        }

        Long roomId;
        try {
            roomId = Long.parseLong(roomIdStr);
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(Map.of("errorMessage", "roomId must be a number"));
        }

        try {
            log.info("🎬 녹화 시작 요청 - roomCode: {}, roomTitle: {}", roomCode, roomTitle);

            // 파일명 생성: "roomTitle_YYYYMMDD_HHMMSS.mp4"
            String fileName = generateRecordingFileName(roomTitle, roomCode);
            String filePath = "vims/recordings/" + fileName;
            // 실제 배포용 S3 키(CloudFront로 서명해서 쓸 키): UUID 기반 ASCII-safe
            String s3Key = "recordings/" + UUID.randomUUID().toString() + ".mp4";
            
            log.info("📁 생성된 파일명: {}", fileName);
            log.info("📂 저장 경로: {}", filePath);
            log.info("🆔 S3 업로드/재생용 키: {}", s3Key);
            
            // LiveKit Egress 서비스로 녹화 시작
            String egressId = egressService.startRoomComposite(roomCode, filePath);

            // ★ 시작 레코드 생성 (status 없이도 OK)
            recordingService.recordStarted(
                roomId, /*courseId=*/ null,
                fileName, s3Key, LocalDateTime.now()
            );
            
            // 응답 데이터 구성
            Map<String, String> result = new HashMap<>();
            result.put("egressId", egressId);
            result.put("roomTitle", roomTitle);
            
            log.info("✅ 녹화 시작 성공 - egressId: {}, fileName: {}", egressId, fileName);
            
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            log.error("❌ 녹화 시작 실패: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError()
                .body(Map.of("errorMessage", "녹화 시작에 실패했습니다: " + e.getMessage()));
        }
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

    // 🆕 녹화 파일명 생성 함수
    private String generateRecordingFileName(String roomTitle, String roomCode) {
        // 현재 날짜/시간 생성
        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
        String timestamp = now.format(formatter);
        
        // 방 제목에서 파일명에 사용할 수 없는 문자 제거
        String sanitizedTitle = sanitizeFileName(roomTitle);
        
        // 파일명 형식: "방제목_YYYYMMDD_HHMMSS.mp4"
        // 예: "팀미팅_20241219_143022.mp4"
        return sanitizedTitle + "_" + timestamp + ".mp4";
    }

    // 🆕 파일명에서 특수문자 제거
    private String sanitizeFileName(String fileName) {
        if (fileName == null || fileName.trim().isEmpty()) {
            return "Recording";
        }
        
        // 파일명에 사용할 수 없는 문자들을 언더스코어로 대체
        // Windows/Linux/Mac에서 사용할 수 없는 문자: < > : " | ? * / \
        String sanitized = fileName
            .replaceAll("[<>:\"/|?*\\\\]", "_")  // 특수문자를 _ 로 대체
            .replaceAll("\\s+", "_")             // 공백을 _ 로 대체
            .replaceAll("_{2,}", "_")            // 연속된 _ 를 하나로 축약
            .trim();
        
        // 앞뒤 언더스코어 제거
        sanitized = sanitized.replaceAll("^_+|_+$", "");
        
        // 길이 제한 (최대 50자)
        if (sanitized.length() > 50) {
            sanitized = sanitized.substring(0, 50);
        }
        
        // 빈 문자열이면 기본값
        if (sanitized.isEmpty()) {
            sanitized = "Recording";
        }
        
        return sanitized;
    }

}
