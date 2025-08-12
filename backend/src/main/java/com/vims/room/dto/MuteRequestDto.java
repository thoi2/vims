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
public class MuteRequestDto {
    
    private String roomCode;
    private List<String> participantNames;
    private List<String> trackSids;
}
