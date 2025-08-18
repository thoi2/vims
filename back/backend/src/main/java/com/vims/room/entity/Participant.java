// Participant.java 수정
package com.vims.room.entity;

import com.vims.user.entity.User;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "participants")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Participant {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private RoomEntity room;

    @Column(name = "user_id") // ManyToOne 대신 직접 ID 저장도 가능
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @Column(name = "guest_name")
    private String guestName;

    @Column(name = "joined_at")
    private LocalDateTime joinedAt = LocalDateTime.now();

    @Column(name = "left_at")
    private LocalDateTime leftAt;

    @Column(name = "is_presenter")
    private Boolean isPresenter = false;

    @Column(name = "total_duration")
    private Integer totalDuration = 0;

    // 비즈니스 메서드
    public String getDisplayName() {
        return userId != null && user != null ? user.getUsername() : guestName;
    }

    public boolean isGuest() {
        return userId == null;
    }
}
