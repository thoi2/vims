package com.vims.notification.listener;


import com.vims.notification.entity.NotificationType;
import com.vims.notification.event.CreateRoomEvent;
import com.vims.notification.repository.CourseParticipantRepository;
import com.vims.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class CreateRoomNotificationListener {

    private final CourseParticipantRepository courseParticipantRepository;
    private final NotificationService notificationService;

    /**
     * AFTER_COMMIT: 방이 생성된 뒤 커밋하면 수행
     */

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(CreateRoomEvent event) {
        //유저 조회
        List<Long> receivers = courseParticipantRepository.findUserIdsByCourseId(event.courseId());
        System.out.println("event = " + event);
        System.out.println("receivers = " + receivers);
        if (receivers.isEmpty()) return;
        

        // 2) payload 조립 (프론트 딥링크/입장 코드 등 최소 정보만 포함)
        Map<String, Object> payload = Map.of(
                "courseId", event.courseId(),
                "roomTitle", event.roomTitle(),
                "roomCode", event.roomCode()
        );


        String message = "선택하신 코스의 "+ event.roomTitle() + " 수업이 시작되었습니다.";

        // 3) 일괄 저장 + 브로드 캐스트
        for(Long receiverId : receivers){
            notificationService.createAndPush(receiverId,NotificationType.CREATE_ROOM,message,payload);
        }

    }

}
