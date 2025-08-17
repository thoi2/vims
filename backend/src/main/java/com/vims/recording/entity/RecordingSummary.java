package com.vims.recording.entity;

import com.vims.recording.dto.ProcessingStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "recording_summary")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecordingSummary {
    @Id
    @Column(name = "recording_id", nullable = false)
    private Integer recordingId;

    // MEDIUMTEXT 매핑 (DDL: MEDIUMTEXT, Hibernate 타입: LONGVARCHAR)
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "summary", columnDefinition = "MEDIUMTEXT")
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ProcessingStatus status = ProcessingStatus.PENDING;

    // DB 기본값/ON UPDATE에 맡김
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;
}
