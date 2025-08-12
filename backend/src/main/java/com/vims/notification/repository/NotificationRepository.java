package com.vims.notification.repository;

import com.vims.notification.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    @Query(
            value = "SELECT * FROM notifications " +
                    "WHERE user_id = :userId " +
                    "  AND id > :afterId  AND is_read = false " +
                    "ORDER BY id ASC " +
                    "LIMIT :limit ",
            nativeQuery = true
    )
    List<Notification> findBacklog(
            @Param("userId") Long userId,
            @Param("afterId") Long afterId,
            @Param("limit") Integer limit);

    // 3) 미읽음 개수 (배지 동기화용)
    @Query("""
        select count(n)
          from Notification n
         where n.userId = :userId
           and n.isRead = false
    """)
    long countUnread(@Param("userId") Long userId);

    // 4) 개별 읽음 처리
    // Modifying 해당 쿼리가 select가 아닌 데이터 변경 쿼리임을 알림
    //clearAutomatically = true: 쿼리 실행 후 영속성 컨텍스트를 비움 (캐시와 DB 값이 불일치하는 것을 막음)
    //flushAutomatically = true: 쿼리 실행 전에 영속성 컨텍스트의 변경 내용을 DB에 flush.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Notification n set n.isRead=true " +
            "where n.id=:id and n.userId=:userId and n.isRead=false")
    int markRead(@Param("userId") Long userId, @Param("id") Long id);

    // 5) 커서 이하 모두 읽음(일괄)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Notification n set n.isRead=true where n.userId=:userId and n.id<=:cursorId and n.isRead=false")
    int markReadUpToCursor(@Param("userId") Long userId, @Param("cursorId") Long cursorId);

    // 6) 오래된 읽은 알림 정리(보관정책)
    @Modifying
    @Query("delete from Notification n where n.userId=:userId and n.isRead=true and n.createdAt < :before")
    int deleteReadBefore(@Param("userId") Long userId, @Param("before") LocalDateTime before);
}
