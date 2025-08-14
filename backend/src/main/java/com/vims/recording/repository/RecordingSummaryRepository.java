// src/main/java/com/vims/recording/repository/RecordingSummaryRepository.java
package com.vims.recording.repository;

import com.vims.recording.entity.RecordingSummary;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecordingSummaryRepository extends JpaRepository<RecordingSummary, Integer> {
}
