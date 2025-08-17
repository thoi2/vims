package com.vims.notification.contoller;


import com.vims.notification.entity.Notification;
import com.vims.notification.repository.EmitterRepository;
import com.vims.notification.service.NotificationService;
import com.vims.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Slf4j
public class NotificationController {

    private final NotificationService notificationService;
    private final EmitterRepository emitterRepository;

    //해당 요청으로 오는 것은 sse 연결이라는 것을 인식하여 한번의 응답으로 연결을 끊지 않는다
    @GetMapping(value = "/stream", produces= MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribe(
            @AuthenticationPrincipal User me, // 스프링 시큐리티가 주입한 유저 정보
            @RequestHeader(value = "Last-Event-ID", required = false) String lastEventId //브라우저가 마지막에 읽은 id를 전송(복구용)
            )
    {
        if (me==null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED); // 게스트 차단 (게스트를 알람을 안보냄)
        }
//        log.info("User: " + me.getUsername() + ", request steram, lastEventId: " + lastEventId);
        long lastId = 0L;
        if (lastEventId!=null && !lastEventId.isBlank()) {
            try{
                lastId = Long.parseLong(lastEventId);
            }catch(NumberFormatException ignored){}
        }

        //1)Emitter 생성
        SseEmitter emitter = emitterRepository.add(me.getId());
        try{
            //2) 백로그 (기존에 읽지 않은 알람) 보여주기
            List<Notification> backlog = notificationService.findBacklog(me.getId(), lastId, 200);
            for(Notification n : backlog){
                System.out.println(n);
                emitter.send(SseEmitter.event()
                        .id(String.valueOf(n.getId()))
                        .name(String.valueOf(n.getType()))
                        .data(notificationService.mapDto(n)));
            }
            // 3) 즉시 연결 확인(초기 핑) → Nginx 등 버퍼링 방지
            emitter.send(SseEmitter.event().name("ping").comment("connected").data("ok"));
        }catch (Exception e) {
            emitter.completeWithError(e); //전송중 오류가 나면 completeWithError를 호출해 정리
            return emitter;
        }
        return emitter;
    }


}
