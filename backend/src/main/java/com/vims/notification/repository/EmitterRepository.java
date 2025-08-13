package com.vims.notification.repository;


import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

//인메모리 Emitter 저장소
@Component
@Slf4j
public class EmitterRepository {
    //클라이언트와 서버 간 SSE 연결을 얼마나 열어 둘지 Timeout 설정
    private static final long DEFAULT_TIMEOUT_MS = 60L * 60L * 1000L; // 1시간(상황에 맞게)
    //유저가 열어둔 sse연결 집합을 관리 , userId로 관리한다. (다중 탭, 여러기기 동시 접속 등의 이유로 SSE연결을 여러개 갖을 수 있다.)
    // CopyOnWriteArraySet: 읽기 쓰기가 매우 빠르고, 쓰기 시에 복사가 발생, 이렇게 되면 순회하는 도중 SseEmiter가 추가 되거나 삭제되어도 문제가 없다
    // 쓰기(사용자 추가 or 제거) 는 적고 주로  userId별 SSE 연결을 읽어오는
    // 로직이 많기 때문에 해당 자료구조를 사용
    private final ConcurrentHashMap<Long, CopyOnWriteArraySet<SseEmitter>> emitters = new ConcurrentHashMap<>();


    // sse 연결 추가
    public SseEmitter add(Long userId) {
        //SseEmitter: spring이 제공하는 SSE 연결 도구, SseEmiter.send로 이벤트를 전송 가능, 클라이언트가 탭을 닫거나 하면 자동 콜백 호출
        //SseEmitter.send()는 블로킹 될수 있어 규모가 크면 오버헤드가 크다
        SseEmitter emitter = new SseEmitter(DEFAULT_TIMEOUT_MS); //정의된 시간 만큼만 sse연결을 유지
        emitters.computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>()).add(emitter);
        //computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>()) 원자적으로 userId에 해당하는 value가 없으면 생성

        //메모리 누수 방지
        emitter.onCompletion(() -> remove(userId, emitter)); //만약 클라이언트가 페이지를 닫으면 sse연결 종료
        emitter.onTimeout(() -> remove(userId, emitter)); //Timeout이 되면 자동 종료
        emitter.onError(e -> remove(userId, emitter));// error 발생시 종료

        return emitter;
    }

    public void remove(Long userId, SseEmitter emitter) {
        var set = emitters.get(userId);
        if (set != null) {
            set.remove(emitter);
            if (set.isEmpty()) {
                emitters.remove(userId);
            }
        }
    }
    public void broadcast(Long userId, SseEmitter.SseEventBuilder event) {
        //SseEmitter.SseEventBuilderL
        var set = emitters.get(userId);
        if (set == null) return;
        //해당 유저의 모든 연결로 이벤트 전송
        for (SseEmitter emitter : set) {
            try {
                emitter.send(event);
            } catch (Exception e) {
                // 끊긴 연결은 정리
                remove(userId, emitter);
            }

        }
    }
    @Scheduled(fixedDelay = 20000)
    public void keepAlive() {
        System.out.println("SSE keepAlive: {} users / {} emitters".formatted( emitters.size(), emitters.values().stream().mapToInt(Set::size).sum()));
        for (var entry : emitters.entrySet()) {
            for (SseEmitter emitter : entry.getValue()) {
                try {
                    emitter.send(SseEmitter.event().name("ping").comment("keepalive"));
                } catch (Exception e) {
                    remove(entry.getKey(), emitter);
                }
            }
        }
    }


}
