package com.vims.room.service;

import com.vims.room.dto.RecordingListResponse;
import com.vims.room.dto.RecordingResponse;
import com.vims.room.entity.Recording;
import com.vims.room.repository.RecordingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class RecordingService {

    private final RecordingRepository recordingRepository;



    /**
     * 특정 녹화 영상 상세 조회 - findById 사용
     * 프론트엔드에서 라이브러리의 비디오 하나를 선택했을 때 사용
     */
    public Optional<RecordingResponse> getRecordingById(Long recordingId) {
        log.info("녹화 영상 {} 상세 조회 시작", recordingId);
        
        try {
            // JPA의 기본 findById 메서드 사용
            Optional<Recording> recording = recordingRepository.findById(recordingId);
            
            if (recording.isPresent()) {
                return Optional.of(RecordingResponse.from(recording.get()));
            } else {
                log.warn("녹화 영상 {}을 찾을 수 없습니다", recordingId);
                return Optional.empty();
            }
            
        } catch (Exception e) {
            log.error("녹화 영상 {} 조회 실패", recordingId, e);
            throw new RuntimeException("녹화 영상 조회에 실패했습니다.", e);
        }
    }

    /**
     * 사용자가 참여한 모든 방의 녹화 영상 조회
     */
    public RecordingListResponse getParticipantRecordings(Long userId) {
        
        try {
            List<Recording> recordings = recordingRepository.findByParticipantUserId(userId);            
            List<RecordingResponse> recordingResponses = recordings.stream()
                    .map(RecordingResponse::from)
                    .collect(Collectors.toList());
            
            return RecordingListResponse.of(recordingResponses);
            
        } catch (Exception e) {
            log.error("사용자 {}가 참여한 방의 녹화 영상 조회 실패", userId, e);
            throw new RuntimeException("참여한 방의 녹화 영상 목록 조회에 실패했습니다.", e);
        }
    }


}
