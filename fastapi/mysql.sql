CREATE TABLE recording_summary (
  recording_id INT NOT NULL,
  summary    TEXT,
  status     VARCHAR(20) DEFAULT 'PENDING',
  created_at DATETIME     DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (recording_id)
) ENGINE=InnoDB;

CREATE INDEX idx_status_updated ON recording_summary (status,updated_at);


CREATE TABLE failed_recording (
    recording_id   BIGINT       NOT NULL PRIMARY KEY,
    text         MEDIUMTEXT   NOT NULL,
    error_msg    TEXT,
    retry_count  INT          DEFAULT 0,
    created_at   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


CREATE INDEX idx_count_created ON failed_recording (retry_count desc, created_at asc);


CREATE TABLE `recording_transcript` (
  `recording_id` INT NOT NULL,
  `gz_text` LONGTEXT NULL,
  `status` VARCHAR(20) DEFAULT 'PENDING',
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`recording_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
