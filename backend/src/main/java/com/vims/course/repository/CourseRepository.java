package com.vims.course.repository;

import com.vims.course.entity.Course;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CourseRepository extends JpaRepository<Course, Long> {

    @EntityGraph(attributePaths = {"schedules", "instructor"})
    List<Course> findByInstructor_IdOrderByCreatedAtDesc(Long instructorId);

    // 강사 userName(부분 일치, 대소문자 무시)로 코스 검색
    @EntityGraph(attributePaths = {"schedules", "instructor"})
    List<Course> findDistinctByInstructor_UsernameContainingIgnoreCaseOrderByCreatedAtDesc(String username);

    // 특정 날짜 범위(start <= s.startDatetime < end)에 시작하는 스케줄이 있는 코스 검색
    @EntityGraph(attributePaths = {"schedules", "instructor"})
    @Query("select distinct c from Course c join c.schedules s " +
           "where s.startDatetime >= :start and s.startDatetime < :end")
    List<Course> findDistinctByScheduleStartBetween(@Param("start") LocalDateTime start,
                                                    @Param("end") LocalDateTime end);

    // 수강생(user_id) 기준 수강 중인 코스 조회
    @EntityGraph(attributePaths = {"schedules", "instructor"})
    @Query("select distinct c from Course c where exists (select 1 from com.vims.course.entity.CourseStudent cs where cs.course = c and cs.user.id = :userId)")
    List<Course> findDistinctByEnrolledUserId(@Param("userId") Long userId);

}
