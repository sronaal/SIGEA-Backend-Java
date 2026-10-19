package com.sigea.studentportal.dto;

import java.time.LocalDate;
import java.util.List;

import com.sigea.attendance.AttendanceStatus;

/**
 * Answer of {@code GET /api/v1/students/me/attendance}: the attendance records of the student and
 * its percentage. The percentage is {@code null} without records. The field names are part of the
 * public API.
 */
public record StudentAttendanceResponse(Integer percentage, List<RecordView> records) {

    public record RecordView(Long assignmentId, String subject, LocalDate date, AttendanceStatus status) {
    }

}
