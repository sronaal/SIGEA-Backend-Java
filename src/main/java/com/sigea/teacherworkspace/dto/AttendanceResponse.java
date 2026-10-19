package com.sigea.teacherworkspace.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Answer of the attendance endpoints of the teacher workspace: the assignment, the session date
 * and the records of that date.
 */
public record AttendanceResponse(Long assignmentId, LocalDate date, List<AttendanceRecordView> records) {
}
