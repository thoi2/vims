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

  public FastApiProducer(@Value("${fastapi.base-url:http://fastapi:8000}") String baseUrl,
                         WebClient.Builder builder) {
    this.webClient = builder.baseUrl(baseUrl).build();
    log.info("FastAPI baseUrl = {}", baseUrl);
  }

  public Mono<JobOut> createJob(Long recordingId, String fileName) {
    return webClient.post()
        .uri(uriBuilder -> uriBuilder.path("/recording/jobs/{id}").build(recordingId))
        .bodyValue(Map.of("recording_id", recordingId, "file_name", fileName))
        .exchangeToMono(resp -> {
          log.info("← [FastAPI] status={}", resp.statusCode());
          return resp.bodyToMono(JobOut.class);
        })
        .doOnError(ex -> log.error("✗ [FastAPI] network/error: {}", ex.toString(), ex));
  }

  @Data
  public static class JobOut {
    @JsonProperty("recording_id") private Long recordingId;
    @JsonProperty("file_name")    private String fileName;
  }
}
