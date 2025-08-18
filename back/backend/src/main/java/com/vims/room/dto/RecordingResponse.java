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

    /** 엔티티 -> DTO(원본 filePath = s3Key 그대로) */
    public static RecordingResponse from(Recording r) {
        return RecordingResponse.builder()
                .id(r.getId())
                .filePath(r.getFilePath())
                .startedAt(r.getStartedAt())
                .createdAt(r.getCreatedAt())
                .build();
    }

    /** 서명된 URL까지 만들어 바로 DTO로 */
    public static RecordingResponse ofSigned(Recording r, String signedUrl) {
        return RecordingResponse.builder()
                .id(r.getId())
                .filePath(signedUrl)
                .startedAt(r.getStartedAt())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
