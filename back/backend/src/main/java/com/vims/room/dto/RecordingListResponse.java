package com.vims.room.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RecordingListResponse {
    private List<RecordingResponse> recordings;

    public static RecordingListResponse of(List<RecordingResponse> recordings) {
        return new RecordingListResponse(recordings);
    }
}
