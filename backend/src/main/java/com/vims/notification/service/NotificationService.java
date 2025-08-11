package com.vims.notification.service;


import com.vims.notification.entity.Notification;
import com.vims.notification.entity.NotificationType;
import com.vims.notification.repository.EmitterRepository;
import com.vims.notification.repository.NotificationRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository repository;
    private final EmitterRepository emitters;

    @Transactional
    public Notification createAndPush(Long userId, NotificationType type, String message, Map<String,Object> payload){
        Notification n = Notification.builder()
                .userId(userId)
                .type(type)
                .message(message)
                .payload(payload)
                .build();
        repository.save(n); //영속화 유실 방지

        var event = SseEmitter.event()
                .id(String.valueOf(n.getId()))   // Last-Event-ID 복구용
                .name(type.name())                      // 타입별 핸들링 쉽게
                .data(mapDto(n))                 // 직렬화될 DTO/Map
                .reconnectTime(5000);            // 클라에게 재연결 간격 힌트
        emitters.broadcast(userId, event);
        return n;
    }

    @Transactional
    public List<Notification> findBacklog(Long userId, long afterId, int limit){
        return repository.findBacklog(userId, afterId, limit);

    }

    public Map<String, Object> mapDto(Notification n) {
        return Map.of(
                "id", n.getId(),
                "type", n.getType(),
                "message", n.getMessage(),
                "payload", n.getPayload(),
                "createdAt", n.getCreatedAt(),
                "isRead", n.isRead()
        );
    }

}
