package com.sigea.guardianaccess.dto;

/**
 * Availability of the attendance percentage of a student. Distinct from
 * {@code com.sigea.attendance.AttendanceStatus}, which is the state of a single session.
 */
public enum AttendanceStatus {
    AVAILABLE,
    UNAVAILABLE
}
