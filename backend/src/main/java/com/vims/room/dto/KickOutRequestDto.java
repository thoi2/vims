package com.vims.room.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

@Data
public class KickOutRequestDto {
    @NotBlank(message = "방 코드는 필수입니다")
    private String roomCode;
    
    @NotEmpty(message = "내쫓을 참가자 목록은 필수입니다")
    private List<String> participantNames;

    // 음소거 시 사용할 트랙 SID 목록 (선택 사항)
    private List<String> trackSids;
}
