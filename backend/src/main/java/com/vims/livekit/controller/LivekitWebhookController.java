package com.vims.livekit.controller;

import java.util.concurrent.CompletableFuture;
import java.time.LocalDateTime;
import java.nio.file.Paths;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.vims.livekit.service.RecordingProcessorService;
import com.vims.room.service.RecordingService;
import com.vims.livekit.producer.FastApiProducer;

import io.livekit.server.WebhookReceiver;
import livekit.LivekitWebhook.WebhookEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequiredArgsConstructor
public class LivekitWebhookController {

    @Value("${livekit.api.key}")
    private String livekitApiKey;

    @Value("${livekit.api.secret}")
    private String livekitApiSecret;

    private final RecordingProcessorService processorService;
    private final RecordingService recordingService;
    private final FastApiProducer fastApiProducer;

    /**
     * LiveKit Webhook endpoint.
     * - 서명 검증 실패: 401
     * - 성공: 200 즉시 반환, 실제 작업은 비동기
     */
    @PostMapping(
        value = {"/livekit/webhook", "/webhooks/livekit"},
        consumes = "application/webhook+json"
    )
    public ResponseEntity<String> receiveWebhook(
            @RequestHeader(name = "Authorization", required = false) String authHeader,
            @RequestBody String payload
    ) {
        if (authHeader == null || authHeader.isBlank()) {
            log.warn("LiveKit webhook: missing Authorization header");
            return ResponseEntity.status(401).body("missing Authorization");
        }

        final WebhookReceiver receiver = new WebhookReceiver(livekitApiKey, livekitApiSecret);
        final WebhookEvent event;
        try {
            event = receiver.receive(payload, authHeader); // 서명/타임스탬프 검증
        } catch (Exception e) {
            log.warn("LiveKit webhook: invalid signature - {}", e.getMessage());
            return ResponseEntity.status(401).body("invalid signature");
        }

        final String type = event.getEvent();
        log.info("LiveKit webhook received: type={}", type);

        // egress 종료 이벤트만 처리
        if ("egress_ended".equals(type) && event.hasEgressInfo()) {
            var info = event.getEgressInfo();

            // 파일 결과가 여러 개인 경우 모두 처리
            info.getFileResultsList().forEach(file -> {
                final String key = file.getFilename(); // 예: openvidu-call/recordings/.../xxx.mp4
                final String fileName = Paths.get(key).getFileName().toString(); // 팀미팅_...mp4
                final double d = file.getDuration();
                final Integer durationSec = d > 0 ? (int) Math.round(d) : null;
                log.info("egress_ended file result: {}", key);

                // 종료 업데이트
                recordingService.markEnded(fileName, LocalDateTime.now(), durationSec);

                // 웹훅 응답은 빠르게, 실제 처리는 비동기로
                CompletableFuture.runAsync(() -> {
                try {
                    Thread.sleep(800);
                    processorService.processRecording(key);

                    Long recId = recordingService.getIdByFileNameOrNull(fileName);
                    fastApiProducer.createJob(recId, fileName)
                        .doOnSubscribe(s -> log.info("→ [FastAPI] POST /recording/jobs/{} body={{recording_id:{}, file_name:{}}}", recId, recId, fileName))
                        .doOnSuccess(body -> log.info("✓ [FastAPI] response={}", body))
                        .doOnError(ex -> log.error("✗ [FastAPI] call failed recId={} : {}", recId, ex.toString(), ex))
                        .subscribe(); // 반드시 구독!

                    log.info("Processed recording: {}", fileName);
                } catch (Exception ex) {
                    log.error("processRecording failed for key={}: {}", key, ex.getMessage(), ex);
                }
                });
            });
        } else {
            log.debug("LiveKit webhook ignored: type={}", type);
        }

        return ResponseEntity.ok("ok");
    }
}
