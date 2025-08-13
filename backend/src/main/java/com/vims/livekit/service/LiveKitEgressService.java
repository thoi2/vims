package com.vims.livekit.service;

import com.vims.livekit.dto.EgressDtos.*;
import io.livekit.server.AccessToken;
import io.livekit.server.RoomName;
import io.livekit.server.RoomRecord;   // roomRecord 권한
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class LiveKitEgressService {

    @Value("${livekit.api.key}")
    private String apiKey;

    @Value("${livekit.api.secret}")
    private String apiSecret;

    @Value("${livekit.base-url:http://127.0.0.1:7880}")
    private String baseUrl; // 예: http://host.docker.internal:7880

    private final RestTemplate restTemplate = new RestTemplate();

    /** roomRecord 권한이 들어간 Bearer 토큰 생성 */
    private String createEgressBearer(String roomName) {
        AccessToken token = new AccessToken(apiKey, apiSecret);
        token.addGrants(new RoomRecord(true));
        if (roomName != null && !roomName.isBlank()) {
            token.addGrants(new RoomName(roomName));
        }
        // TTL 단위는 초(sec). 120초 = 2분
        token.setTtl(120L);
        return "Bearer " + token.toJwt();
    }

    /** 발화자 자동 포커스 녹화 시작 (사용자 정의 파일 경로 지원) */
    public String startRoomComposite(String roomName, String customFilePath) {
        log.info("🎬 LiveKit Egress 시작 - roomName: {}, filePath: {}", roomName, customFilePath);

        String finalFilePath = (customFilePath != null && !customFilePath.trim().isEmpty())
            ? customFilePath
            : "vims/recordings/{room_name}-{time}.mp4"; // 기본값

        StartRoomCompositeReq req = StartRoomCompositeReq.builder()
            .room_name(roomName)
            .layout("speaker") // "speaker" | "grid" 등
            .file_outputs(List.of(
                FileOutput.builder()
                    .filepath(finalFilePath)
                    .file_type("MP4")
                    .build()
            ))
            .build();

        HttpHeaders hdr = new HttpHeaders();
        hdr.setContentType(MediaType.APPLICATION_JSON);
        hdr.set("Authorization", createEgressBearer(roomName));

        HttpEntity<StartRoomCompositeReq> entity = new HttpEntity<>(req, hdr);

        try {
            String url = baseUrl + "/twirp/livekit.Egress/StartRoomCompositeEgress";
            log.info("LiveKit Egress API 호출: {}", url);
            log.info("요청 데이터: room_name={}, layout={}, filepath={}", req.getRoom_name(), req.getLayout(), finalFilePath);

            ResponseEntity<StartResp> res = restTemplate.exchange(
                url, HttpMethod.POST, entity, StartResp.class);

            if (!res.getStatusCode().is2xxSuccessful() || res.getBody() == null) {
                String errorMsg = "Egress start failed: " + res.getStatusCode();
                log.error("❌ {}", errorMsg);
                throw new RuntimeException(errorMsg);
            }

            String egressId = res.getBody().getEgress_id();
            log.info("✅ LiveKit Egress 시작 성공 - egressId: {}", egressId);
            return egressId;

        } catch (Exception e) {
            log.error("❌ LiveKit Egress 시작 실패: {}", e.getMessage(), e);
            throw new RuntimeException("LiveKit Egress 시작 실패: " + e.getMessage(), e);
        }
    }

    /** 녹화 중지 */
    public String stopEgress(String egressId) {
        StopReq req = new StopReq();
        req.setEgress_id(egressId);

        HttpHeaders hdr = new HttpHeaders();
        hdr.setContentType(MediaType.APPLICATION_JSON);
        hdr.set("Authorization", createEgressBearer(null)); // stop은 roomName 불필요

        HttpEntity<StopReq> entity = new HttpEntity<>(req, hdr);
        ResponseEntity<StopResp> res = restTemplate.exchange(
            baseUrl + "/twirp/livekit.Egress/StopEgress",
            HttpMethod.POST, entity, StopResp.class);

        if (!res.getStatusCode().is2xxSuccessful() || res.getBody() == null) {
            throw new RuntimeException("Egress stop failed: " + res.getStatusCode());
        }
        return res.getBody().getEgress_id();
    }
}
