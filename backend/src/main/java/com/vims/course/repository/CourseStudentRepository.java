package com.vims.course.repository;

import com.vims.course.entity.CourseStudent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CourseStudentRepository extends JpaRepository<CourseStudent, Long> {
    boolean existsByCourse_IdAndEmail(Long courseId, String email);
    Optional<CourseStudent> findByCourse_IdAndEmail(Long courseId, String email);
}


