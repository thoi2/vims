package com.vims.notification.event;

// 이벤트: 댓글이 "DB 커밋"된 뒤 알림을 쏘기 위한 정보
public record CommentCreatedEvent(
        Long commentId,         // 어떤 댓글이 생성됐는지 (알림 payload/링크에 필수)
        Long recordingId,       // 어떤 강의/녹화에 달린 댓글인지 (호스트 찾기)
        CommentType type,       // 일반 댓글인지/대댓글인지
        Long parentCommentId,    // 대댓글이면 부모 댓글 ID(일반 댓글이면 null)
        Long writerId
) {}