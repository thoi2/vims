// RoomInfoDto.java (프론트엔드에서 사용)
package com.vims.room.dto;

import lombok.Data;
import lombok.Builder;
import java.time.LocalDateTime;

@Data
@Builder
public class RoomInfoDto {
    private Long id;
    private String title;
    private String description;
    private String roomCode;
    private String hostName;
    private Long hostUserId;
    private Boolean isOpenToEveryone;
    private Integer maxParticipants;
    private Boolean isRecordingEnabled;
    private LocalDateTime scheduledStartTime;
    private LocalDateTime scheduledEndTime;
    private LocalDateTime createdAt;
}
