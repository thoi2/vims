package com.vims.course.entity;

import com.vims.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "courses")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    // 코스 참여 코드(비밀번호)
    @Column(name = "code", length = 100)
    private String code;

    // 강사 정보 (다대일)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id", nullable = false)
    private User instructor;

    // 정기적인 강의 여부
    @Column(name = "is_recurring", nullable = false)
    private boolean isRecurring = false;

    // 생성일시
    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    // course_schedules 와 일대다 관계 매핑
    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CourseSchedule> schedules = new ArrayList<>();

    @Builder
    public Course(String title, String description, String code, User instructor, boolean isRecurring) {
        this.title = title;
        this.description = description;
        this.code = code;
        this.instructor = instructor;
        this.isRecurring = isRecurring;
        this.createdAt = LocalDateTime.now();
    }

    // 연관관계 편의 메서드
    public void addSchedule(CourseSchedule schedule) {
        schedules.add(schedule);
        schedule.setCourse(this);
    }
}
