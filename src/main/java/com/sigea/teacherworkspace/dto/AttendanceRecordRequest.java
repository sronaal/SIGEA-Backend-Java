package com.sigea.teacherworkspace.dto;

import com.sigea.attendance.AttendanceStatus;

import jakarta.validation.constraints.NotNull;

/**
 * One record of an attendance batch: the student and its state in the session. The field names
 * are part of the public API.
 */
public record AttendanceRecordRequest(
        @NotNull Long studentId,
        @NotNull AttendanceStatus status) {
}
