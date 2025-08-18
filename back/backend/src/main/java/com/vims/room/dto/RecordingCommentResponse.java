package com.vims.room.dto;

import com.vims.room.entity.RecordingComment;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordingCommentResponse {
    
    private Long id;
    private String content;
    private Long writerId;
    private String username;
    private LocalDateTime createdAt;
    
    /**
     * RecordingComment 엔티티를 DTO로 변환
     */
    public static RecordingCommentResponse from(RecordingComment comment) {
        return RecordingCommentResponse.builder()
                .id(comment.getId())
                .content(comment.getContent())
                .writerId(comment.getWriter().getId())
                .username(comment.getWriter().getUsername())
                .createdAt(comment.getCreatedAt())
                .build();
    }
}
