// RoomJoinRequestDto.java
package com.vims.room.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;
import jakarta.validation.constraints.NotBlank; // 변경
import jakarta.validation.constraints.Size;

@Data
public class RoomJoinRequestDto {
    @NotBlank(message = "방 코드는 필수입니다")
    private String roomCode;
    
    @NotBlank(message = "참가자 이름은 필수입니다")
    @Size(max = 100, message = "참가자 이름은 100자 이하여야 합니다")
    private String participantName;
    
    private Boolean isGuest;
    private Long userId;
}
