package com.vims.chat.controller;

import com.vims.chat.dto.RoomChatMessage;
import com.vims.chat.service.RoomChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class RoomChatController {

    private final RoomChatService roomChatService;

    @MessageMapping("/room.send")
    public void sendRoomMessage(@Payload RoomChatMessage chatMessage) {
        // 일반 채팅 메시지 처리
        roomChatService.sendMessage(chatMessage);
    }
}