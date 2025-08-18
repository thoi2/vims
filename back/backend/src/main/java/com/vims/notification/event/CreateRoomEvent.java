package com.vims.notification.event;

import jakarta.validation.constraints.NotBlank;
import org.springframework.context.ApplicationEvent;

public record CreateRoomEvent(
        Long courseId,
        String roomTitle,
        String roomCode
){

}
