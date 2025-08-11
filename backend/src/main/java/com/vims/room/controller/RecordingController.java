package com.vims.room.controller;

import com.vims.room.dto.RecordingListResponse;
import com.vims.room.dto.RecordingResponse;
import com.vims.room.dto.RecordingCommentResponse;
import com.vims.room.service.RecordingService;
import com.vims.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/recording")
@RequiredArgsConstructor
@Slf4j
public class RecordingController {

    private final RecordingService recordingService;

    /**
     * 본인이 참가했던 모든 회의의 녹화를 반환
     * 프론트엔드 요청: GET /api/recording/library/{userId}
     */
    @GetMapping("/library/{userId}")
    public ResponseEntity<?> getUserParticipatedRecordings(
            @PathVariable Long userId) {
                
        try {
            
            // 본인이 참가했던 모든 회의의 녹화 조회
            RecordingListResponse response = recordingService.getParticipantRecordings(userId);
            return ResponseEntity.ok(response.getRecordings());
            
        } catch (Exception e) {
            log.error("사용자 {}가 참가한 녹화 영상 조회 실패", userId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("참가한 회의 녹화 조회에 실패했습니다: " + e.getMessage());
        }
    }

    /**
     * recordingId로 딱 하나의 비디오를 반환 - findById 사용
     * 프론트엔드 요청: GET /api/recording/{recordingId}
     * 라이브러리에서 비디오 하나를 선택했을 때 사용
     */
    @GetMapping("/{recordingId}")
    public ResponseEntity<?> getRecordingById(
            @PathVariable Long recordingId) {        
        try {
            // recordingId로 딱 하나의 비디오 조회
            Optional<RecordingResponse> response = recordingService.getRecordingById(recordingId);
            if (response.isPresent()) {
                RecordingResponse recording = response.get();
                return ResponseEntity.ok(recording);
            } else {
                log.warn("존재하지 않는 녹화 영상 조회 시도: {}", recordingId);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("요청한 녹화 영상을 찾을 수 없습니다.");
            }
            
        } catch (Exception e) {
            log.error("녹화 영상 {} 상세 조회 실패", recordingId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("녹화 영상 조회에 실패했습니다: " + e.getMessage());
        }
    }

    /**
     * recordingId에 해당하는 댓글들을 리스트로 반환
     * 프론트엔드 요청: GET /api/recording/{recordingId}/comments
     */
    @GetMapping("/{recordingId}/comments")
    public ResponseEntity<?> getRecordingComments(
            @PathVariable Long recordingId) {
        try {
            // recordingId로 해당 영상의 댓글들 조회
            List<RecordingCommentResponse> comments = recordingService.getRecordingComments(recordingId);
            return ResponseEntity.ok(comments);
            
        } catch (Exception e) {
            log.error("녹화 영상 {} 댓글 조회 실패", recordingId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("댓글 조회에 실패했습니다: " + e.getMessage());
        }
    }

    /**
     * 특정 댓글의 대댓글들을 리스트로 반환
     * 프론트엔드 요청: GET /api/recording/comments/{parentCommentId}/replies
     */
    @GetMapping("/comments/{parentCommentId}/replies")
    public ResponseEntity<?> getRecordingCommentReplies(
            @PathVariable Long parentCommentId) {
        try {
            // parentCommentId로 해당 댓글의 대댓글들 조회
            List<RecordingCommentResponse> replies = recordingService.getRecordingCommentReplies(parentCommentId);
            return ResponseEntity.ok(replies);
            
        } catch (Exception e) {
            log.error("댓글 {} 대댓글 조회 실패", parentCommentId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("대댓글 조회에 실패했습니다: " + e.getMessage());
        }
    }
}