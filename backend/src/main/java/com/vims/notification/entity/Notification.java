package com.vims.notification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.springframework.data.annotation.CreatedDate;

import java.time.LocalDateTime;
import java.util.Map;

@Entity
@Table(
        name = "notifications",
        indexes = {}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@ToString
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING) //테이블에 저장 될때 enum 타입의 변수 명으로 저장
    @Column(name = "type", nullable = false)
    private NotificationType type;

    @Column(name = "message", nullable = false, length = 255)
    private String message; //알람에 보일 짧은 문구

    //Map.of("inviteLinkId", linkId, "creatorId", ownerId)
    //Map.of("courseId", courseId, "inviterId", inviterId, "courseTitle", title)
    //Map.of("lectureId", lectureId, "commentId", commentId, "excerpt", excerpt, "authorId", studentId)
    //Map.of("parentCommentId", parentId, "replyId", replyId, "excerpt", excerpt, "replierId", userId)
    @Convert(converter = JsonMapConverter.class)// 저장 할 대 Map 객체를 Json 문자열로 변환해 저장, 읽어 올대 Json문자열을 Map으로 변환
    @Lob //payload의 길이가 들쑥날쑥 할 수 있기 때문에 Lob을 붙여서 DB가 긴문자열을 수용할 수 있도록 mapping
    @Column(name = "payload")
    private Map<String, Object> payload;// 세부 메타데이터(lectureId, commentId, excerpt, applicantName 등)

    //읽음 여부
    @Column(name = "is_read", nullable = false)
    private boolean isRead;           // 읽음 여부(뱃지/필터 용)

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;        // 생성 시각(UTC 권장)

    public void markRead() {
        this.isRead = true;
    }
}
