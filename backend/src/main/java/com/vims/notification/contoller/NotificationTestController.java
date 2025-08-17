package com.vims.notification.contoller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vims.notification.entity.Notification;
import com.vims.notification.entity.NotificationType;
import com.vims.notification.service.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationTestController {
    private final NotificationService notifications;
    private final ObjectMapper objectMapper = new ObjectMapper(); // payload 직렬화용

    /**
     * 테스트용: 알림 1건을 즉시 생성하고 브로드캐스트까지 수행
     * - 운영 로직/AFTER_COMMIT 훅을 타지 않고 바로 NotificationService.createAndPush(...) 호출
     */
    @PostMapping(value = "/test", consumes = MediaType.APPLICATION_JSON_VALUE)
    public TestResp fire(@Valid @RequestBody TestReq req) throws Exception {
        String payloadJson = (req.payload() == null) ? "{}" : objectMapper.writeValueAsString(req.payload());
        System.out.println("test:  " + req.payload());
        Notification n = notifications.createAndPush(
                req.userId(),
                req.type(),   // 서비스가 문자열 타입을 받는 경우
                req.message(),
                req.payload()
        );

        return new TestResp("OK", n.getId(), String.valueOf(n.getType()), n.getMessage());
    }

    // ====== DTOs ======
    public record TestReq(
            @NotNull Long userId,                 // 알림 수신자 (SSE 구독한 사용자 ID)
            @NotNull NotificationType type,       // ENROLL_REQUEST, QUESTION_COMMENT, REPLY_COMMENT, (옵션) INVITE_LINK
            @NotNull String message,              // 짧은 안내 문구
            Map<String, Object> payload,          // 자유 JSON (null 허용)
            Long refId                            // 관련 리소스 ID(댓글/신청 등)
    ) {}

    public record TestResp(String status, Long id, String type, String message) {}


}
