package com.vims.chat.service;

import com.vims.chat.dto.RoomChatMessage;
import com.vims.chat.entity.Message;
import com.vims.room.entity.RoomEntity;
import com.vims.chat.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class RoomChatService {

    private final com.vims.room.service.RoomService roomService;
    private final MessageRepository messageRepository;

        @Transactional
    public void sendMessage(RoomChatMessage chatMessage) {
        // 방이 존재하는지 확인
        RoomEntity room = roomService.findByRoomCode(chatMessage.getRoomCode())
                .orElse(null);
        
        if (room == null) {
            log.warn("Room not found with code: {}", chatMessage.getRoomCode());
            return;
        }
        
        chatMessage.setTimestamp(LocalDateTime.now());

        // DB에 채팅 메시지 저장
        Message messageEntity = new Message(
            room.getId(),
            chatMessage.getSenderId().longValue(),
            chatMessage.getContent()
        );
        messageRepository.save(messageEntity);
        
        log.info("Room message sent from {} in room {}",
                chatMessage.getSenderName(), chatMessage.getRoomCode());
    }
}