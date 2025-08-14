package com.vims.notification.service;


import com.vims.notification.entity.Notification;
import com.vims.notification.entity.NotificationType;
import com.vims.notification.repository.EmitterRepository;
import com.vims.notification.repository.NotificationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {
    private final NotificationRepository repository;
    private final EmitterRepository emitters;

    @Transactional(propagation = Propagation.REQUIRES_NEW) // 새 트랜잭션 보장
    public Notification createAndPush(Long userId, NotificationType type, String message, Map<String,Object> payload){
        log.info("in createAndPush");
        log.info("payload = {}",payload);
        Notification n = Notification.builder()
                .userId(userId)
                .type(type)
                .message(message)
                .payload(payload)
                .createdAt(LocalDateTime.now())
                .isRead(false)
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
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", n.getId());
        dto.put("userId",   n.getUserId());
        dto.put("type",     n.getType() != null ? n.getType().name() : null);
        dto.put("message",  n.getMessage());           // null 허용
        dto.put("createdAt",n.getCreatedAt());         // null 가능성 대비
        dto.put("payload",  n.getPayload());           // null 허용
        dto.put("isRead",   n.isRead());
        return dto;

    }

}
