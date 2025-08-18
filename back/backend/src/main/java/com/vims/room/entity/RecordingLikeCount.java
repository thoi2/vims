package com.vims.room.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "recording_like_count")
public class RecordingLikeCount {
    @Id
    @Column(name = "recording_id")
    private Long recordingId;

    @Column(name = "like_count")
    private Integer likeCount = 0;
}