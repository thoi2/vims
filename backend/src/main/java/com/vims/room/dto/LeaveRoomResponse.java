// dto/LeaveRoomResponse.java
package com.vims.room.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
public class LeaveRoomResponse {
    private boolean success;
    private String message;
    private String participantName;
    private String roomCode;
    private LocalDateTime leftAt;
}
