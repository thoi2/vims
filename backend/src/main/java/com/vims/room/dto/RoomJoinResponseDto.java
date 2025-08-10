// RoomJoinResponseDto.java
package com.vims.room.dto;

import lombok.Data;
import lombok.Builder;

@Data
@Builder
public class RoomJoinResponseDto {
    private String token;
    private String roomName;
    private String participantName;
    private Boolean isGuest;
    private Long participantId;
}
