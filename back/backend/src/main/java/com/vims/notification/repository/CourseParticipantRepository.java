package com.vims.notification.repository;

import com.vims.course.entity.CourseStudent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CourseParticipantRepository extends JpaRepository<CourseStudent, Long>{

    @Query("SELECT cp.user.id FROM CourseStudent cp " +
            "WHERE cp.course.id = :courseId")
    List<Long> findUserIdsByCourseId(Long courseId);
}
