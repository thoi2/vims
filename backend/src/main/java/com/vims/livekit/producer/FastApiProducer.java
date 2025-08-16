package com.vims.livekit.producer;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

@Component
@Slf4j
public class FastApiProducer {

    private final WebClient webClient;

    // 생성자 주입: @Value + WebClient.Builder
    public FastApiProducer(
            @Value("${fastapi.base-url:http://fastapi:8000}") String baseUrl,
            WebClient.Builder builder
    ) {
        this.webClient = builder.baseUrl(baseUrl).build();
        log.info("FastAPI baseUrl = {}", baseUrl);
    }

    // 권장: recordingId는 Long로
    public Mono<JobOut> createJob(Long recordingId, String fileName) {
        return webClient.post()
                .uri(uriBuilder -> uriBuilder
                        .path("/recording/jobs/{id}")
                        .build(recordingId))
                .bodyValue(Map.of(
                        "recording_id", recordingId,
                        "file_name", fileName
                ))
                .retrieve()
                .bodyToMono(JobOut.class);
    }

    @Data
    public static class JobOut {
        @JsonProperty("recording_id")  // 응답이 snake_case면 이렇게 매핑
        private Long recordingId;
        @JsonProperty("file_name")
        private String fileName;
    }
}
