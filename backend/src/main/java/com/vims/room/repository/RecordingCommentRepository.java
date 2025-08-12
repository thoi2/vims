package com.vims.room.repository;

import com.vims.room.entity.RecordingComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecordingCommentRepository extends JpaRepository<RecordingComment, Long> {

    /**
     * 특정 녹화 영상의 삭제되지 않은 최상위 댓글들을 생성일자 순으로 조회 (대댓글 제외)
     */
    @Query("SELECT rc FROM RecordingComment rc WHERE rc.recording.id = :recordingId AND rc.deleted = false AND rc.parentComment IS NULL ORDER BY rc.createdAt ASC")
    List<RecordingComment> findByRecordingIdAndNotDeleted(@Param("recordingId") Long recordingId);

    /**
     * 특정 댓글의 대댓글들을 생성일자 순으로 조회 (삭제되지 않은 댓글만)
     */
    @Query("SELECT rc FROM RecordingComment rc WHERE rc.parentComment.id = :parentCommentId AND rc.deleted = false ORDER BY rc.createdAt ASC")
    List<RecordingComment> findRepliesByParentCommentId(@Param("parentCommentId") Long parentCommentId);
}
