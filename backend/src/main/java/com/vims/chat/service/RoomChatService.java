// RoomChatService.java
package com.vims.chat.service;

import com.vims.chat.dto.RoomChatMessage;
import com.vims.chat.entity.Message;
import com.vims.room.entity.RoomEntity;
import com.vims.chat.repository.MessageRepository;
import com.vims.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RoomChatService {

    private final com.vims.room.service.RoomService roomService;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    // ❌ SimpMessagingTemplate 완전 제거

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

        // DB에 채팅 메시지 저장만 (WebSocket 제거)
        Message messageEntity = new Message(
                room.getId(),
                chatMessage.getSenderId(),
                chatMessage.getContent()
        );
        messageRepository.save(messageEntity);

        // ❌ WebSocket 브로드캐스트 제거
        // messagingTemplate.convertAndSend("/topic/room/" + chatMessage.getRoomCode(), chatMessage);

        log.info("Room message saved to DB from {} in room {}",
                chatMessage.getSenderName(), chatMessage.getRoomCode());
    }

    /**
     * 방의 저장된 채팅 메시지 조회
     */
    @Transactional(readOnly = true)
    public List<RoomChatMessage> getChatHistory(String roomCode) {
        RoomEntity room = roomService.findByRoomCode(roomCode).orElse(null);
        if (room == null) {
            return List.of();
        }

        List<Message> messages = messageRepository.findMessagesByRoomId(room.getId());

        return messages.stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    private RoomChatMessage convertToDto(Message message) {
        String senderName = "Unknown";
        if (message.getSender() != null) {
            senderName = message.getSender().getUsername();
        }

        return new RoomChatMessage(
                null, // roomCode는 필요시 설정
                message.getSenderId(),
                senderName,
                message.getContent(),
                message.getCreatedAt()
        );
    }
}
