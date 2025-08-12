package com.vims.room.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateRecordingCommentRequest {
    
    @NotBlank(message = "댓글 내용은 필수입니다")
    @Size(max = 3000, message = "댓글은 3000자 이하여야 합니다")
    private String content;
    
    // 대댓글인 경우 부모 댓글 ID (선택적)
    private Long parentCommentId;

}
