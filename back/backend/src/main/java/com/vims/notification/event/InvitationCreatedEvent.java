package com.vims.notification.event;

public record InvitationCreatedEvent(
        Long courseId,       // 수신자 집합을 계산하기 위한 key (이 코스의 수강생 전체)
        String roomCode     // 프론트가 바로 이동할 때 필요한 딥링크/메타
) {}
