package com.vims.notification.listener;

import com.vims.notification.entity.NotificationType;
import com.vims.notification.event.CommentCreatedEvent;
import com.vims.notification.event.CommentType;
import com.vims.notification.service.NotificationService;
import com.vims.room.entity.Recording;
import com.vims.room.entity.RoomEntity;
import com.vims.room.repository.RecordingCommentRepository;
import com.vims.room.repository.RecordingRepository;
import com.vims.room.repository.RoomRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;


@Slf4j
@Component
@RequiredArgsConstructor
public class CommentNotificationListener {

    private final NotificationService notificationService;
    private final RecordingRepository recordingRepository;
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(CommentCreatedEvent event) {
        try {
            if (event.type() == CommentType.REPLY) {
                handleReply(event);
            } else {
                handleComment(event);
            }
        } catch (Exception e) {
            // AFTER_COMMIT 훅은 비즈니스 트랜잭션과 분리되어 있으므로, 예외는 삼켜지지 않게 로깅
            log.error("Failed to send comment notification. event={}", event, e);
        }
    }

    private void handleReply(CommentCreatedEvent event) {
        Long parentCommentId = event.parentCommentId();
        if (parentCommentId == null) {
            log.debug("Skip reply notification: parentCommentId is null. event={}", event);
            return;
        }

        // 1) 수신자: 부모 댓글 작성자 ID
        Long receiverId = event.parentCommentId();

        if (receiverId == null || receiverId.equals(event.writerId())) {
            log.debug("Skip reply notification: receiver is null or self. receiverId={}, writerId={}",
                    receiverId, event.writerId());
            return;
        }

        // 2) 제목/호스트 타이틀(메시지용)
        var roomInfo = recordingRepository.findRoomInfoByRecordingId(event.recordingId())
                .orElse(null);
        if (roomInfo == null) {
            log.warn("RoomInfo not found for recordingId={}", event.recordingId());
            return;
        }

        String title = roomInfo.getTitle();
        String message = title + " 다시보기에 대댓글이 달렸습니다.";
        Map<String, Object> payload = Map.of(
                "recordingId", event.recordingId(),
                "parentCommentId", parentCommentId
                // "commentId", event.commentId()   // 이벤트에 있으면 넣기 권장
        );

        // 3) 푸시
        createAndPush(receiverId, NotificationType.REPLY_COMMENT, message, payload);
    }

    private void handleComment(CommentCreatedEvent event) {
        // 1) 녹화/강의의 호스트 + 타이틀 바로 조회(프로젝션)
        var roomInfoOpt = recordingRepository.findRoomInfoByRecordingId(event.recordingId());

        roomInfoOpt.ifPresentOrElse(roomInfo -> {
            Long hostId = roomInfo.getHostUserId();
            if (hostId == null || hostId.equals(event.writerId())) {
                log.debug("Skip comment notification: host is null or self. hostId={}, writerId={}",
                        hostId, event.writerId());
                return;
            }

            String message = roomInfo.getTitle() + " 다시보기에 새로운 질문 댓글이 달렸습니다.";
            Map<String, Object> payload = Map.of(
                    "recordingId", event.recordingId()
                    // "commentId", event.commentId() // 이벤트에 있으면 넣기 권장
            );

            createAndPush(hostId, NotificationType.QUESTION_COMMENT, message, payload);

        }, () -> log.warn("RoomInfo not found for recordingId={}", event.recordingId()));
    }

    /** NotificationService가 Map을 받지 못한다면 여기서 JSON 문자열로 바꿔서 넘겨주세요. */
    private void createAndPush(Long receiverId,
                               NotificationType type,
                               String message,
                               Map<String, Object> payload) {
        // (A) NotificationService에 Map 오버로드가 있는 경우
        notificationService.createAndPush(receiverId, type, message, payload);


    }



}
