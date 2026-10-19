package com.sigea.teacherworkspace.dto;

/**
 * A teaching assignment of the professor: the subject, the group it teaches, the academic year,
 * the period and the number of enrolled students.
 */
public record TeacherAssignmentView(Long id, String subject, String grade, String group, int academicYear,
        Integer period, long studentCount) {
}
