package com.vims.notification.listener;

import com.vims.notification.entity.NotificationType;
import com.vims.notification.event.CommentCreatedEvent;
import com.vims.notification.event.EnrollmentCreatedEvent;
import com.vims.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class EnrollmentNotificationListener {

    private final NotificationService notificationService;
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(EnrollmentCreatedEvent event) {

        // 2) payload 조립 (프론트 딥링크/입장 코드 등 최소 정보만 포함)
        Map<String, Object> payload = Map.of(
                "courseId", event.courseId(),
                "courseTitle", event.courseTitle(),
                "instructorId",event.instructorId()
        );


        notificationService.createAndPush(
                event.instructorId(),
                NotificationType.ENROLL_REQUEST,
                event.userName()+"님이 " + event.courseTitle()+ " 수업을 수강신청 했습니다.",
                payload
        );
    }
}
