// src/main/java/com/vims/recording/repository/RecordingTranscriptRepository.java
package com.vims.recording.repository;

import com.vims.recording.entity.RecordingTranscript;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecordingTranscriptRepository extends JpaRepository<RecordingTranscript, Integer> {
}
