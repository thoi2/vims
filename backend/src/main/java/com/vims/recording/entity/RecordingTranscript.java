// src/main/java/com/vims/recording/entity/RecordingTranscript.java
package com.vims.recording.entity;

import com.vims.recording.dto.ProcessingStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "recording_transcript")
@Getter @Setter
@NoArgsConstructor
public class RecordingTranscript {

    @Id
    @Column(name = "recording_id", nullable = false)
    private Integer recordingId;

    @Lob
    @Column(name = "gz_text")
    private String gzText; // gzip+base64 예상

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private ProcessingStatus status = ProcessingStatus.PENDING;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;
}
