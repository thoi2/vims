package com.vims.notification.service;


import com.vims.notification.dto.ReadResult;
import com.vims.notification.repository.EmitterRepository;
import com.vims.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationReadService {
    private final NotificationRepository repository;
    private final EmitterRepository emitters;

    // 최신 미읽음 개수 (선택: 비용이 크면 생략하고 프론트가 로컬에서 -1 해도 됨)
    @Transactional
    public ReadResult readOne(Long userId, Long notifId) {
        // 개별 읽음
        int updated = repository.markRead(userId, notifId);

        // 최신 미읽음 개수 (선택: 비용이 크면 생략하고 프론트가 로컬에서 -1 해도 됨)
        long unread = repository.countUnread(userId);

        // 다중 탭/디바이스 동기화용 SSE 발행
        var event = SseEmitter.event()
                .name("READ")                                // 프론트에서 READ 이벤트로 수신
                .data(Map.of("mode", "one", "id", notifId, "updated", updated, "unread", unread));
        emitters.broadcast(userId, event);

        return new ReadResult(updated, unread);
    }

    @Transactional
    public ReadResult readUpTo(Long userId,Long cursorId) {
        int updated = repository.markReadUpToCursor(userId, cursorId);
        long unread = repository.countUnread(userId);
        var event = SseEmitter.event()
                .name("READ")
                .data(Map.of("mode", "upto", "cursor", cursorId, "updated", updated, "unread", unread));
        emitters.broadcast(userId, event);
        return new ReadResult(updated, unread);
    }
}