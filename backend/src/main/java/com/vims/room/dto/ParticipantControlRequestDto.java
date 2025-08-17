package com.vims.room.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ParticipantControlRequestDto {
    
    private String roomCode;
    private List<String> participantNames;
    private List<String> trackSids;
    private String controlType; // "mute_audio", "mute_video", "stop_screen_share"
    private boolean enable; // true: 활성화, false: 비활성화
}
