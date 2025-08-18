// src/main/java/com/vims/recording/controller/RecordingController.java
package com.vims.recording.controller;


import com.vims.recording.dto.RecordingSummaryResponse;

import com.vims.recording.service.RecordingQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/recordings")
public class RecordingSummaryController {

    private final RecordingQueryService service;

    @GetMapping("/{recordingId}/summary")
    public ResponseEntity<RecordingSummaryResponse> getSummary(@PathVariable int recordingId) {
        return ResponseEntity.ok(service.getSummary(recordingId));
    }




}
