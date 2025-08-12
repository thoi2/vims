// src/main/java/com/vims/recording/dto/RecordingSummaryResponse.java
package com.vims.recording.dto;

import java.time.LocalDateTime;

public record RecordingSummaryResponse(
        Integer recordingId,
        ProcessingStatus status,
        String summary,              // DONE일 때만 값
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
