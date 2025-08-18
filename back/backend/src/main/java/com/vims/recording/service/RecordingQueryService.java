// src/main/java/com/vims/recording/service/RecordingQueryService.java
package com.vims.recording.service;

import com.vims.recording.dto.*;
import com.vims.recording.entity.RecordingSummary;

import com.vims.recording.repository.RecordingSummaryRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class RecordingQueryService {

    private final RecordingSummaryRepository summaryRepo;


    @Transactional(readOnly = true)
    public RecordingSummaryResponse getSummary(int recordingId) {
        RecordingSummary s = summaryRepo.findById(recordingId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "summary not found"));
        String body = (s.getStatus() == ProcessingStatus.DONE) ? s.getSummary() : null;
        return new RecordingSummaryResponse(
                s.getRecordingId(), s.getStatus(), body, s.getCreatedAt(), s.getUpdatedAt()
        );
    }




}
