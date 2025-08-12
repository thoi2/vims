// src/main/java/com/vims/livekit/service/LiveKitEgressService.java
package com.vims.livekit.service;

import com.vims.livekit.dto.EgressDtos.*;
import io.livekit.server.AccessToken;
import io.livekit.server.RoomName;
import io.livekit.server.RoomRecord;   // roomRecord 권한
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LiveKitEgressService {

    @Value("${livekit.api.key}")
    private String apiKey;
    @Value("${livekit.api.secret}")
    private String apiSecret;
    @Value("${livekit.base-url:http://127.0.0.1:7880}")
    private String baseUrl; // 예: http://127.0.0.1:7880

    private final RestTemplate restTemplate = new RestTemplate();

    /** roomRecord 권한이 들어간 Bearer 토큰 생성 */
    private String createEgressBearer(String roomName) {
        AccessToken token = new AccessToken(apiKey, apiSecret);
        token.addGrants(
                new RoomRecord(true),  // egress API 호출에 필요 :contentReference[oaicite:8]{index=8}
                new RoomName(roomName)
        );
        // 서버-서버 호출용으로 짧게(예: 2분)
        token.setTtl(120_000L);
        return "Bearer " + token.toJwt();
    }

    /** 발화자 자동 포커스 녹화 시작 (layout='speaker') */
    public String startRoomComposite(String roomName, String optionalFilepathPrefix) {
        StartRoomCompositeReq req = StartRoomCompositeReq.builder()
            .room_name(roomName)
            .layout("speaker") // 기본값: 화자 중심 자동 전환
            .file_outputs(StartRoomCompositeReq.Outputs.builder()
                .encoded_file_outputs(List.of(
                    StartRoomCompositeReq.FileOutput.builder()
                        // 원하는 경로 지정
                        .filepath("vims/recordings/{room_name}-{time}.mp4")
                        .build()))
                .build())
            .build();

        HttpHeaders hdr = new HttpHeaders();
        hdr.setContentType(MediaType.APPLICATION_JSON);
        hdr.set("Authorization", createEgressBearer(roomName));

        HttpEntity<StartRoomCompositeReq> entity = new HttpEntity<>(req, hdr);
        ResponseEntity<StartResp> res = restTemplate.exchange(
                baseUrl + "/twirp/livekit.Egress/StartRoomCompositeEgress",
                HttpMethod.POST, entity, StartResp.class);

        if (!res.getStatusCode().is2xxSuccessful() || res.getBody() == null) {
            throw new RuntimeException("Egress start failed: " + res.getStatusCode());
        }
        return res.getBody().getEgress_id();
    }

    /** 녹화 중지 */
    public String stopEgress(String egressId) {
        StopReq req = new StopReq();
        req.setEgress_id(egressId);

        HttpHeaders hdr = new HttpHeaders();
        hdr.setContentType(MediaType.APPLICATION_JSON);
        // stop은 특정 room 권한이 필요 없지만, 동일 토큰을 재사용해도 무방
        hdr.set("Authorization", createEgressBearer(null));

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
