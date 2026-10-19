package com.sigea.teacherworkspace.dto;

import com.sigea.attendance.AttendanceStatus;

/**
 * A persisted attendance record: the student and its state in the session.
 */
public record AttendanceRecordView(Long studentId, AttendanceStatus status) {
}
