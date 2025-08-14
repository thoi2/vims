// dto/RoomLeaveRequestDto.java
package com.vims.room.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString
public class RoomLeaveRequestDto {
    @NotBlank(message = "회의실 코드는 필수입니다")
    private String roomCode;
    
    @NotBlank(message = "참가자 이름은 필수입니다")
    private String participantName;

    Long userId;
}
