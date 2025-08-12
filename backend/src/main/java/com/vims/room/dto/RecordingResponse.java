package com.vims.room.dto;

import com.vims.room.entity.Recording;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecordingResponse {
    private Long id;
    private String filePath;
    private LocalDateTime startedAt;
    private LocalDateTime createdAt;

    public static RecordingResponse from(Recording recording) {
        return RecordingResponse.builder()
                .id(recording.getId())
                .filePath(recording.getFilePath())
                .startedAt(recording.getStartedAt())
                .createdAt(recording.getCreatedAt())
                .build();
    }
}
