// RoomChatController.java
package com.vims.chat.controller;

import com.vims.chat.dto.RoomChatMessage;
import com.vims.chat.service.RoomChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController  // @Controller 제거, @RestController만 사용
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class RoomChatController {

    private final RoomChatService roomChatService;

    // ❌ @MessageMapping 제거 - WebSocket 사용 안함
    // ✅ REST API로 변경
    @PostMapping("/send")
    public ResponseEntity<?> sendMessage(@RequestBody RoomChatMessage chatMessage) {
        try {
            roomChatService.sendMessage(chatMessage);
            return ResponseEntity.ok().body("Message sent successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to send message: " + e.getMessage());
        }
    }

    /**
     * 방의 채팅 기록 조회
     */
    @GetMapping("/history/{roomCode}")
    public ResponseEntity<List<RoomChatMessage>> getChatHistory(@PathVariable String roomCode) {
        try {
            List<RoomChatMessage> history = roomChatService.getChatHistory(roomCode);
            return ResponseEntity.ok(history);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
