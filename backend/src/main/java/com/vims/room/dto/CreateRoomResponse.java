package com.vims.room.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRoomResponse {
    private Long id;  // ✅ roomId → id로 변경 (일관성)
    private String roomCode;
    private String title;
    private String description;
    private Long hostUserId;  // ✅ Integer → Long으로 변경
    private Integer maxParticipants;
    private Boolean isRecordingEnabled;
    private Boolean isOpenToEveryone;  // ✅ 추가
    private LocalDateTime scheduledStartTime;  // ✅ 추가
    private LocalDateTime scheduledEndTime;    // ✅ 추가
    private LocalDateTime createdAt;
    private String profileImageUrl;

    // ✅ 간단한 생성자도 추가
    public CreateRoomResponse(Long id, String roomCode, String title, String description,
                              Long hostUserId, Integer maxParticipants, Boolean isRecordingEnabled,
                              Boolean isOpenToEveryone, LocalDateTime createdAt) {
        this.id = id;
        this.roomCode = roomCode;
        this.title = title;
        this.description = description;
        this.hostUserId = hostUserId;
        this.maxParticipants = maxParticipants;
        this.isRecordingEnabled = isRecordingEnabled;
        this.isOpenToEveryone = isOpenToEveryone;
        this.createdAt = createdAt;
    }
}
