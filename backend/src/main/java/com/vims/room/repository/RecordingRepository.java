package com.vims.room.repository;

import com.vims.room.entity.Recording;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecordingRepository extends JpaRepository<Recording, Long> {

    /**
     * 사용자가 참여한 방의 모든 녹화 영상 조회 (참가자 기준)
     */
    @Query("SELECT r FROM Recording r JOIN Participant p ON r.room = p.room WHERE p.userId = :userId")
    List<Recording> findByParticipantUserId(@Param("userId") Long userId);

    Optional<Recording> findByFileName(String fileName);


    interface RoomInfo {
        Long getHostUserId();
        String getTitle();
    }
    @Query("""
           select r.room.hostUserId as hostUserId, r.room.title as title
           from Recording r
           where r.id = :id
           """)
    Optional<RoomInfo> findRoomInfoByRecordingId(@Param("id") Long id);


}
