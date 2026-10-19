package com.sigea.attendance;

import org.springframework.data.jpa.repository.JpaRepository;

/** Read access to {@code asistencias}: the attendance of the students in a teaching assignment. */
public interface AttendanceRepository extends JpaRepository<Attendance, Long> {
}
