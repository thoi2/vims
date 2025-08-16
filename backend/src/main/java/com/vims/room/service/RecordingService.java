package com.vims.room.service;

import com.vims.notification.event.CommentCreatedEvent;
import com.vims.notification.event.CommentType;
import com.vims.room.dto.RecordingListResponse;
import com.vims.room.dto.RecordingResponse;
import com.vims.room.dto.RecordingCommentResponse;
import com.vims.room.entity.Recording;
import com.vims.room.entity.RecordingComment;
import com.vims.room.repository.RecordingRepository;
import com.vims.room.repository.RecordingCommentRepository;
import com.vims.user.entity.User;
import com.vims.user.repository.UserRepository;
import com.vims.room.entity.RoomEntity;
import com.vims.course.entity.Course;
import com.vims.cdn.CloudFrontSignerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.LocalDateTime;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class RecordingService {

    private final RecordingRepository recordingRepository;
    private final RecordingCommentRepository recordingCommentRepository;
    private final UserRepository userRepository;
    private final CloudFrontSignerService cfSigner;
    private final ApplicationEventPublisher events;

    @PersistenceContext
    private EntityManager entityManager;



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
                Recording r = recording.get();
                RecordingResponse dto = RecordingResponse.from(r);
                dto.setFilePath(sign(r.getFilePath())); // ★ filePath를 서명 URL로 대체
                return Optional.of(dto);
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
                    .map(r -> {
                        RecordingResponse dto = RecordingResponse.from(r);
                        dto.setFilePath(sign(r.getFilePath())); // ★ 각 항목에 서명 URL 적용
                        return dto;
                    })
                    .collect(Collectors.toList());

            return RecordingListResponse.of(recordingResponses);

        } catch (Exception e) {
            log.error("사용자 {}가 참여한 방의 녹화 영상 조회 실패", userId, e);
            throw new RuntimeException("참여한 방의 녹화 영상 목록 조회에 실패했습니다.", e);
        }
    }


    // 서명 헬퍼 (실패 시 null 반환 → 프런트에서 처리)
    private String sign(String key) {
        try {
            if (key == null || key.isBlank()) return null;
            return cfSigner.signPath(key, Duration.ofMinutes(10)); // TTL 10분
        } catch (Exception e) {
            log.warn("Failed to sign playback URL for key={}", key, e);
            return null;
        }
    }

    /**
     * 특정 녹화 영상의 댓글들을 조회 (쿼리 기반으로 효율적 처리)
     */
    public List<RecordingCommentResponse> getRecordingComments(Long recordingId) {
        
        try {
            // 데이터베이스 레벨에서 필터링 및 정렬 처리
            List<RecordingComment> comments = recordingCommentRepository.findByRecordingIdAndNotDeleted(recordingId);
            
            // 엔티티를 DTO로 변환
            return comments.stream()
                    .map(RecordingCommentResponse::from)
                    .collect(Collectors.toList());
            
        } catch (Exception e) {
            log.error("녹화 영상 {} 댓글 조회 실패", recordingId, e);
            throw new RuntimeException("댓글 조회에 실패했습니다.", e);
        }
    }

    /**
     * 특정 댓글의 대댓글들을 조회
     */
    public List<RecordingCommentResponse> getRecordingCommentReplies(Long parentCommentId) {
        log.info("댓글 {} 대댓글 조회 시작", parentCommentId);
        
        try {
            // 데이터베이스 레벨에서 대댓글 조회
            List<RecordingComment> replies = recordingCommentRepository.findRepliesByParentCommentId(parentCommentId);
            
            // 엔티티를 DTO로 변환
            return replies.stream()
                    .map(RecordingCommentResponse::from)
                    .collect(Collectors.toList());
            
        } catch (Exception e) {
            log.error("댓글 {} 대댓글 조회 실패", parentCommentId, e);
            throw new RuntimeException("대댓글 조회에 실패했습니다.", e);
        }
    }

    /**
     * 녹화 영상에 댓글 작성
     */
    @Transactional
    public RecordingCommentResponse createRecordingComment(Long recordingId, String content, Long writerId) {
        log.info("녹화 영상 {} 댓글 작성 시작, 작성자: {}", recordingId, writerId);
        
        try {
            Recording recording = recordingRepository.findById(recordingId)
                   .orElseThrow(() -> new RuntimeException("존재하지 않는 녹화 영상입니다."));
            
            User writer = userRepository.findById(writerId)
                    .orElseThrow(() -> new RuntimeException("존재하지 않는 사용자입니다."));
            
            // 댓글 엔티티 생성
            RecordingComment comment = new RecordingComment();
            comment.setContent(content);
            comment.setRecording(recording);
            comment.setWriter(writer);
            comment.setCreatedAt(LocalDateTime.now());
            comment.setDeleted(false);
            
            // 댓글 저장
            RecordingComment savedComment = recordingCommentRepository.save(comment);
            events.publishEvent(new CommentCreatedEvent(savedComment.getId(), recordingId, CommentType.COMMENT,null,writerId));
            log.info("댓글 작성 완료: {}", savedComment.getId());
            return RecordingCommentResponse.from(savedComment);
            
        } catch (Exception e) {
            log.error("녹화 영상 {} 댓글 작성 실패", recordingId, e);
            throw new RuntimeException("댓글 작성에 실패했습니다.", e);
        }
    }

    /**
     * 댓글에 대댓글 작성
     */
    @Transactional
    public RecordingCommentResponse createRecordingCommentReply(Long parentCommentId, String content, Long writerId) {
        log.info("댓글 {} 대댓글 작성 시작, 작성자: {}", parentCommentId, writerId);
        
        try {
            // 부모 댓글 존재 여부 확인
            RecordingComment parentComment = recordingCommentRepository.findById(parentCommentId)
                    .orElseThrow(() -> new RuntimeException("존재하지 않는 댓글입니다."));
            
            // 부모 댓글을 명시적으로 영속성 컨텍스트에 저장
            log.info("부모 댓글 조회 완료: id={}, content={}", parentComment.getId(), parentComment.getContent());
            
            // 부모 댓글이 삭제된 댓글인지 확인
            if (parentComment.getDeleted()) {
                throw new RuntimeException("삭제된 댓글에는 답글을 작성할 수 없습니다.");
            }
            
            // 사용자 존재 여부 확인
            User writer = userRepository.findById(writerId)
                    .orElseThrow(() -> new RuntimeException("존재하지 않는 사용자입니다."));
            
            // 대댓글 엔티티 생성
            RecordingComment reply = new RecordingComment();
            reply.setContent(content);
            reply.setRecording(parentComment.getRecording());
            reply.setParentComment(parentComment);
            reply.setWriter(writer);
            reply.setCreatedAt(LocalDateTime.now());
            reply.setDeleted(false);
            
            // 디버깅 로그 추가
            log.info("대댓글 저장 전 상태 확인:");
            log.info("  - parentCommentId: {}", parentCommentId);
            log.info("  - parentComment: {}", parentComment != null ? parentComment.getId() : "null");
            log.info("  - reply.getParentComment(): {}", reply.getParentComment() != null ? reply.getParentComment().getId() : "null");
            
            // 대댓글 저장
            RecordingComment savedReply = recordingCommentRepository.save(reply);
            
            // 강제로 DB에 flush (즉시 SQL 실행)
            entityManager.flush();
            
            // 저장 후 확인 로그
            log.info("대댓글 저장 후 상태 확인:");
            log.info("  - savedReply.getId(): {}", savedReply.getId());
            log.info("  - savedReply.getParentComment(): {}", savedReply.getParentComment() != null ? savedReply.getParentComment().getId() : "null");
            
            // DB에서 다시 조회해서 확인
            RecordingComment reloadedReply = recordingCommentRepository.findById(savedReply.getId()).orElse(null);
            log.info("DB에서 다시 조회한 결과:");
            log.info("  - reloadedReply.getParentComment(): {}", reloadedReply != null && reloadedReply.getParentComment() != null ? reloadedReply.getParentComment().getId() : "null");
            
            log.info("대댓글 작성 완료: {}", savedReply.getId());
            events.publishEvent(new CommentCreatedEvent(reloadedReply.getId(), parentComment.getRecording().getId(), CommentType.REPLY,parentComment.getWriter().getId(),writerId));
            return RecordingCommentResponse.from(savedReply);
            
        } catch (Exception e) {
            log.error("댓글 {} 대댓글 작성 실패", parentCommentId, e);
            throw new RuntimeException("대댓글 작성에 실패했습니다.", e);
        }
    }

    /**
     * 댓글/대댓글 삭제 -deleted 컬럼을 true로 변경
     */
    @Transactional
    public void deleteRecordingComment(Long commentId, Long userId) {
        log.info("댓글/대댓글 {} 삭제 시작, 사용자: {}", commentId, userId);
        
        try {
            // 댓글 존재 여부 확인
            RecordingComment comment = recordingCommentRepository.findById(commentId)
                    .orElseThrow(() -> new RuntimeException("존재하지 않는 댓글입니다."));
            
            // 이미 삭제된 댓글인지 확인
            if (comment.getDeleted()) {
                throw new RuntimeException("이미 삭제된 댓글입니다.");
            }
            
            // 작성자 본인인지 확인
            if (!comment.getWriter().getId().equals(userId)) {
                throw new RuntimeException("본인이 작성한 댓글만 삭제할 수 있습니다.");
            }
            
            // 삭제 처리 (deleted 컬럼을 true로 변경)
            comment.setDeleted(true);
            recordingCommentRepository.save(comment);
            
            String commentType = comment.getParentComment() != null ? "대댓글" : "댓글";
            log.info("{} 삭제 완료: {}", commentType, commentId);
            
        } catch (Exception e) {
            log.error("댓글 {} 삭제 실패", commentId, e);
            throw new RuntimeException("댓글 삭제에 실패했습니다.", e);
        }
    }

    // -------------------- 추가: 녹화 라이프사이클 메서드 3개 --------------------

    /** 녹화 시작 직후 호출: fileName 기준 중복 생성 방지하여 레코드 생성 */
    @Transactional
    public Recording recordStarted(Long roomId, Long courseId, String fileName, String s3Key, LocalDateTime startedAt) {
        return recordingRepository.findByFileName(fileName).orElseGet(() -> {
            Recording r = Recording.builder()
                .room(entityManager.getReference(RoomEntity.class, roomId))               // NOT NULL
                .course(courseId != null ? entityManager.getReference(Course.class, courseId) : null)
                .fileName(fileName)                                                      // UNIQUE
                .filePath(s3Key)                                                         // 최종 S3 키 (예: recordings/xxx.mp4)
                .startedAt(startedAt != null ? startedAt : LocalDateTime.now())
                .build();
            return recordingRepository.save(r);
        });
    }

    /** 웹훅 egress_ended에서 호출: 종료 시각/길이 업데이트 */
    @Transactional
    public void markEnded(String fileName, LocalDateTime endedAt, Integer durationSec) {
        recordingRepository.findByFileName(fileName).ifPresent(r -> {
            r.setEndedAt(endedAt != null ? endedAt : LocalDateTime.now());
            if (durationSec != null) r.setDuration(durationSec);
        });
    }

    /** 업로더(Processor)에서 호출: 업로드 완료 후 파일 크기 업데이트 */
    @Transactional
    public void markUploaded(String fileName, long fileSizeBytes) {
        recordingRepository.findByFileName(fileName).ifPresent(r -> r.setFileSize(fileSizeBytes));
    }

    public Long getIdByFileNameOrNull(String fileName) {
        return recordingRepository.findByFileName(fileName)
                .map(Recording::getId)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public String getS3KeyByFileName(String fileName) {
        return recordingRepository.findByFileName(fileName)
                .map(Recording::getFilePath)
                .orElse(null);
    }

    @Transactional
    public void updateS3Key(String fileName, String newS3Key) {
        recordingRepository.findByFileName(fileName).ifPresent(r -> {
            r.setFilePath(newS3Key);
        });
    }

}
