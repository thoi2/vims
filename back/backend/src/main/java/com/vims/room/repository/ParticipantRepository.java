// ParticipantRepository.java
package com.vims.room.repository;

import com.vims.room.entity.Participant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ParticipantRepository extends JpaRepository<Participant, Long> {
    
    @Query("SELECT COUNT(p) FROM Participant p WHERE p.room.id = :roomId AND p.leftAt IS NULL")
    Long countActiveParticipantsByRoomId(@Param("roomId") Long roomId);

    @Query("SELECT p FROM Participant p WHERE p.room.id = :roomId AND p.leftAt IS NULL")
    List<Participant> findByRoomIdAndLeftAtIsNull(@Param("roomId") Long roomId);

    @Query("SELECT p FROM Participant p WHERE p.room.id = :roomId AND p.userId = :userId AND p.leftAt IS NULL")
    Optional<Participant> findActiveParticipantByRoomIdAndUserId(
        @Param("roomId") Long roomId, 
        @Param("userId") Long userId
    );

    boolean existsByRoomIdAndUserId(Long roomId, Long userId);

    // 방 안에서 해당 게스트 이름이 존재하는지 확인
    boolean existsByRoom_IdAndUserIdIsNullAndGuestName(Long roomId, String guestName);
}
