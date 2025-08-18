package com.vims.notification.entity;

public enum NotificationType {
    INVITE_LINK,        // 링크 초대
    ENROLL_REQUEST,      // 코스(강의) 신청(학생)
    QUESTION_COMMENT,   // 내 강의(교수) 질문 댓글
    CREATE_ROOM, //방생성
    REPLY_COMMENT       // 내 댓글에 대댓글
}