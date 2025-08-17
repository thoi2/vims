-- MySQL initialization script for VIMS application

-- 1. Create database
CREATE DATABASE IF NOT EXISTS vims CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE vims;

-- 2. users
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    oauth_provider ENUM('GOOGLE', 'LOCAL'),
    oauth_id VARCHAR(255),
    username VARCHAR(100),
    email VARCHAR(255) NOT NULL UNIQUE,
    profile_image_url VARCHAR(512),
    role ENUM('GUEST', 'GENERAL') NOT NULL,
    password_hash VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_users_email (email)
);

CREATE TABLE courses (
     id BIGINT AUTO_INCREMENT NOT NULL PRIMARY KEY,
     title VARCHAR(255),
     description TEXT,
     instructor_id BIGINT,
     created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
     is_recurring BOOLEAN NOT NULL DEFAULT FALSE,
     code VARCHAR(100),
     CONSTRAINT fk_courses_instructor
         FOREIGN KEY (instructor_id)
             REFERENCES users(id)
             ON DELETE CASCADE
);

CREATE TABLE course_students (
     id BIGINT AUTO_INCREMENT NOT NULL PRIMARY KEY,
     course_id BIGINT NOT NULL,
     user_id BIGINT NULL,
     created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
     CONSTRAINT fk_course_students_course
         FOREIGN KEY (course_id) REFERENCES courses(id)
             ON DELETE CASCADE,
     CONSTRAINT fk_course_students_user
         FOREIGN KEY (user_id) REFERENCES users(id)
             ON DELETE CASCADE
);

CREATE TABLE course_schedules (
      id BIGINT AUTO_INCREMENT NOT NULL PRIMARY KEY,
      course_id BIGINT NOT NULL,
      start_datetime DATETIME NOT NULL,
      end_datetime DATETIME NOT NULL,
      day_of_week TINYINT,
      start_time TIME,
      end_time TIME,
      recurrence_end_date DATE,
      INDEX idx_course (course_id),
      CONSTRAINT fk_course_schedules_course
          FOREIGN KEY (course_id) REFERENCES courses(id)
              ON DELETE CASCADE
);


-- 4. rooms
CREATE TABLE IF NOT EXISTS rooms (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    room_code VARCHAR(20) NOT NULL UNIQUE,
    host_user_id BIGINT NOT NULL,
    course_id BIGINT,
    max_participants INT DEFAULT 10,
    password VARCHAR(255),
    is_recording_enabled BOOLEAN DEFAULT FALSE,
    scheduled_start_time TIMESTAMP,
    scheduled_end_time TIMESTAMP,
    is_open_to_everyone BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    is_closed BOOLEAN DEFAULT FALSE,

    FOREIGN KEY (host_user_id) REFERENCES users(id),
    FOREIGN KEY (course_id) REFERENCES courses(id),

    INDEX idx_rooms_course_created (course_id, created_at DESC)
);

-- 5. participants
CREATE TABLE IF NOT EXISTS participants (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id BIGINT NOT NULL,
    user_id BIGINT,
    guest_name VARCHAR(100),
    joined_at TIMESTAMP,
    left_at TIMESTAMP,
    is_presenter BOOLEAN DEFAULT FALSE,
    total_duration INT DEFAULT 0,

    FOREIGN KEY (room_id) REFERENCES rooms(id),
    FOREIGN KEY (user_id) REFERENCES users(id),

    INDEX idx_part_user_room (user_id, room_id),
    INDEX idx_part_room_user (room_id, user_id)
);

-- 6. messages
CREATE TABLE IF NOT EXISTS messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id BIGINT NULL COMMENT '강의장 채팅용 (rooms.id 참조)',
    sender_id BIGINT NOT NULL COMMENT '발신자 (users.id 참조)',
    content TEXT NOT NULL COMMENT '메시지 내용',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '생성 시간',

    FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE,
    FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE,

    INDEX idx_room_messages (room_id, created_at)
);

-- 7. recordings
CREATE TABLE IF NOT EXISTS recordings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id BIGINT NOT NULL,
    course_id BIGINT NULL,
    file_name VARCHAR(255),
    file_path VARCHAR(1024),
    file_size BIGINT,
    duration INT,
    started_at TIMESTAMP,
    ended_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (room_id) REFERENCES rooms(id),
    FOREIGN KEY (course_id) REFERENCES courses(id),

    INDEX idx_rec_course_started (course_id, started_at DESC),
    INDEX idx_rec_room (room_id)
);

-- 8. recording_comment
CREATE TABLE IF NOT EXISTS recording_comment (
    comment_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    content VARCHAR(3000),
    recording_id BIGINT NOT NULL,
    parent_comment_id BIGINT NULL,
    writer_id BIGINT NOT NULL,
    deleted BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (recording_id) REFERENCES recordings(id),
    FOREIGN KEY (parent_comment_id) REFERENCES recording_comment(comment_id),
    FOREIGN KEY (writer_id) REFERENCES users(id)
);

-- 9. recording_like
CREATE TABLE IF NOT EXISTS recording_like (
    recording_like_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recording_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (recording_id) REFERENCES recordings(id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    
    UNIQUE KEY uk_recording_user (recording_id, user_id)
);

-- 10. recording_like_count
CREATE TABLE IF NOT EXISTS recording_like_count (
    recording_id BIGINT PRIMARY KEY,
    like_count INT DEFAULT 0,

    FOREIGN KEY (recording_id) REFERENCES recordings(id)
);



-- 12. 샘플 사용자 추가
INSERT INTO users (oauth_provider, oauth_id, username, email, profile_image_url, role, password_hash)
VALUES 
  ('GOOGLE', 'oauth123', 'Alice', 'alice@example.com', '', 'GENERAL', 'hash1'),
  ('LOCAL', 'oauth456', 'Bob', 'bob@example.com', '', 'GENERAL', 'hash2'),
  ('GOOGLE', 'oauth789', 'Charlie', 'charlie@example.com', '', 'GUEST', NULL);

-- 13. 샘플 룸 추가 (Alice, Bob이 방장)
INSERT INTO rooms (title, description, room_code, host_user_id, max_participants, is_recording_enabled, is_open_to_everyone)
VALUES
  ('Spring Boot 기초 강의', '스프링 부트 기초 개념을 다룹니다', 'ROOM001', 1, 20, TRUE, TRUE),
  ('WebRTC 실습방', 'WebRTC를 이용한 화상 채팅 실습', 'ROOM002', 2, 10, FALSE, FALSE);

-- AI 기능을 위한 테이블
CREATE TABLE recording_summary (
    recording_id BIGINT NOT NULL,
    summary    MEDIUMTEXT,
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
