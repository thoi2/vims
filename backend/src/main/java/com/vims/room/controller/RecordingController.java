package com.vims.room.controller;

import com.vims.room.dto.RecordingListResponse;
import com.vims.room.dto.RecordingResponse;
import com.vims.room.dto.RecordingCommentResponse;
import com.vims.room.dto.CreateRecordingCommentRequest;
import com.vims.room.service.RecordingService;
import com.vims.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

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
            
            // LOG: 프런트로 나가는 목록 요약(개수 + 최대 3건 샘플)
            var items = response.getRecordings();
            log.info("[API] GET /api/recording/library/{} -> {} items", userId, items.size());
            if (!items.isEmpty()) {
                String sample = items.stream()
                        .limit(3)
                        .map(r -> String.format("#%d %s", r.getId(), safeUrlForLog(r.getFilePath())))
                        .collect(Collectors.joining(", "));
                log.debug("[API] library sample: {}", sample);
            }
            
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

                // LOG: 프런트로 나가는 단일 아이템 요약(서명 URL은 마스킹)
                log.info("[API] GET /api/recording/{} -> id={}, path={}",
                        recordingId, recording.getId(), safeUrlForLog(recording.getFilePath()));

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

    // 로그용 마스킹 헬퍼 (서명 토큰/쿼리스트링 제거)
    private String safeUrlForLog(String url) {
        if (url == null) return "null";
        int q = url.indexOf('?');
        return (q > 0) ? url.substring(0, q) + "?..." : url;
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

    /**
     * 녹화 영상에 댓글 작성 (댓글 및 대댓글)
     * 프론트엔드 요청: POST /api/recording/{recordingId}/comments
     */
    @PostMapping("/{recordingId}/comments")
    public ResponseEntity<?> createRecordingComment(
            @PathVariable Long recordingId,
            @Valid @RequestBody CreateRecordingCommentRequest request,
            @AuthenticationPrincipal User user) {
        try {
            // 요청 데이터 로깅
            log.info("댓글 작성 요청 받음:");
            log.info("  - recordingId: {}", recordingId);
            log.info("  - request.getContent(): {}", request.getContent());
            log.info("  - request.getParentCommentId(): {}", request.getParentCommentId());
            log.info("  - user.getId(): {}", user.getId());
            
            RecordingCommentResponse response;
            
            // 대댓글인 경우와 일반 댓글인 경우 분기 처리
            if (request.getParentCommentId() != null) {
                // 대댓글 작성
                response = recordingService.createRecordingCommentReply(
                    request.getParentCommentId(), 
                    request.getContent(), 
                    user.getId()
                );

                log.info("대댓글 작성 완료: recordingId={}, parentCommentId={}, writerId={}", 
                        recordingId, request.getParentCommentId(), user.getId());
            } else {
                // 일반 댓글 작성
                response = recordingService.createRecordingComment(
                    recordingId, 
                    request.getContent(), 
                    user.getId()
                );
                log.info("댓글 작성 완료: recordingId={}, writerId={}", recordingId, user.getId());
            }
            
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
            
        } catch (RuntimeException e) {
            log.error("댓글 작성 실패: recordingId={}, writerId={}", recordingId, user.getId(), e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("댓글 작성에 실패했습니다: " + e.getMessage());
        } catch (Exception e) {
            log.error("댓글 작성 중 서버 오류: recordingId={}, writerId={}", recordingId, user.getId(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("댓글 작성에 실패했습니다: " + e.getMessage());
        }
    }

    /**
     * 댓글/대댓글 삭제 - deleted 컬럼을 true로 변경
     */
    @GetMapping("/{commentId}/comments/delete")
    public ResponseEntity<?> deleteRecordingComment(
            @PathVariable Long commentId,
            @AuthenticationPrincipal User user) {
        try {
            // 요청 파라미터 로깅
            log.info("댓글 삭제 요청 받음: commentId={}, userId={}", 
                    commentId, user.getId());
            
            // 댓글/대댓글 삭제 처리
            recordingService.deleteRecordingComment(commentId, user.getId());
            
            log.info("댓글/대댓글 삭제 완료: commentId={}, userId={}", 
                    commentId, user.getId());
            
            return ResponseEntity.ok("댓글이 성공적으로 삭제되었습니다.");
            
        } catch (RuntimeException e) {
            log.error("댓글/대댓글 삭제 실패: commentId={}, userId={}", 
                    commentId, user.getId(), e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("댓글 삭제에 실패했습니다: " + e.getMessage());
        } catch (Exception e) {
            log.error("댓글/대댓글 삭제 중 서버 오류: commentId={}, userId={}", 
                    commentId, user.getId(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("댓글 삭제에 실패했습니다: " + e.getMessage());
        }
    }
}