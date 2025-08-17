package com.vims.notification.event;

public record EnrollmentCreatedEvent(
        Long instructorId,
        Long courseId,
        String courseTitle, // 코스 참여 코드(필수)
        String userName
) {}
