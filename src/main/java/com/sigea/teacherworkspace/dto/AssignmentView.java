package com.sigea.teacherworkspace.dto;

/**
 * The teaching assignment a student list belongs to.
 */
public record AssignmentView(Long id, String subject, String grade, String group, int academicYear) {
}
