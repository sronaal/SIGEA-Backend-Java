package com.sigea.attendance;

/** Attendance state of a student in a session (authoritative spec: {@code asistencias.estado}). */
public enum AttendanceStatus {
    PRESENTE,
    AUSENTE,
    TARDE,
    JUSTIFICADO
}
