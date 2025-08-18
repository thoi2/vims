// MessageRepository.java
package com.vims.chat.repository;

import com.vims.chat.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

    // 방의 모든 채팅 메시지 조회 (시간순 정렬)
    @Query("SELECT m FROM Message m LEFT JOIN FETCH m.sender " +
            "WHERE m.roomId = :roomId " +
            "ORDER BY m.createdAt ASC")
    List<Message> findMessagesByRoomId(@Param("roomId") Long roomId);

    // 강의장 채팅 메시지 조회 (최신순 - 페이징용)
    @Query("SELECT m FROM Message m WHERE m.roomId = :roomId ORDER BY m.createdAt DESC")
    Page<Message> findLectureChatMessages(@Param("roomId") Long roomId, Pageable pageable);
}
