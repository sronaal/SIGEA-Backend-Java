package com.sigea.attendance.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sigea.attendance.Attendance;

/** Access to {@code asistencias}: the attendance of the students in a teaching assignment. */
public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    /**
     * @param assignmentId the teaching assignment of the route
     * @param fecha the session date
     * @return the attendance records of the assignment on that date
     */
    List<Attendance> findByAssignmentIdAndFecha(Long assignmentId, LocalDate fecha);

}
