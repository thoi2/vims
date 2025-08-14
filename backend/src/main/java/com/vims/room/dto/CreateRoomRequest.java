package com.vims.room.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateRoomRequest {
    @NotBlank(message = "회의실 제목은 필수입니다")
    private String title;

    private String description;

    private Long courseId;
    @NotNull(message = "호스트 사용자 ID는 필수입니다")
    private Long hostUserId;  // ✅ Integer → Long으로 변경
    private String courseCode;
    @NotBlank(message = "참가자 이름은 필수입니다")
    private String participantName;

    @Min(value = 1, message = "최대 참여자 수는 1명 이상이어야 합니다")
    @Max(value = 100, message = "최대 참여자 수는 100명을 초과할 수 없습니다")
    private Integer maxParticipants = 100;

    private String password; // Optional
    private Boolean isRecordingEnabled = false;
    private LocalDateTime scheduledStartTime; // Optional
    private LocalDateTime scheduledEndTime; // Optional
    private Boolean isOpenToEveryone = false;
}
