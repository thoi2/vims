package com.vims.user.dto;

import lombok.Data;

@Data
public class DeleteUserRequest {
    private String verificationCode;  // 이메일로 받은 인증 코드
}
