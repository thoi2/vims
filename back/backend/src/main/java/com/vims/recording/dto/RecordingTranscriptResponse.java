// src/main/java/com/vims/recording/dto/RecordingTranscriptResponse.java
package com.vims.recording.dto;

import java.time.LocalDateTime;

public record RecordingTranscriptResponse(
        Integer recordingId,
        ProcessingStatus status,
        String text,                // 요청 시 디코드 가능
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
