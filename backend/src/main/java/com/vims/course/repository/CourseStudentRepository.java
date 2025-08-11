package com.vims.course.repository;

import com.vims.course.entity.CourseStudent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;


@Repository
public interface CourseStudentRepository extends JpaRepository<CourseStudent, Long> {

}


