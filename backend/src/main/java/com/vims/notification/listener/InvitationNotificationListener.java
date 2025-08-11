package com.vims.notification.listener;


import com.vims.notification.entity.Notification;
import com.vims.notification.entity.NotificationType;
import com.vims.notification.event.InvitationCreatedEvent;
import com.vims.notification.repository.CourseParticipantRepository;
import com.vims.notification.service.NotificationService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class InvitationNotificationListener {

    private final CourseParticipantRepository courseParticipantRepository;
    private final NotificationService notificationService;

    /**
     * AFTER_COMMIT: 방이 생성된 뒤 커밋하면 수행
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(InvitationCreatedEvent event) {
        //유저 조회
        List<Long> receivers = courseParticipantRepository.findUserIdsByCourseId(event.courseId());
        if (receivers.isEmpty()) return;


        // 2) payload 조립 (프론트 딥링크/입장 코드 등 최소 정보만 포함)
        Map<String, Object> payload = Map.of(
                "courseId", event.courseId(),
                "roomCode", event.roomCode()
        );


        String message = "수업에 등록 되었습니다.";

        // 3) 일괄 저장 + 브로드 캐스트
        for(Long receiverId : receivers){
            notificationService.createAndPush(receiverId,NotificationType.INVITE_LINK,message,payload);
        }

    }

}
