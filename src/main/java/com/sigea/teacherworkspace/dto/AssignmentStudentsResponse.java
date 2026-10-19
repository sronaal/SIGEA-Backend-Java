package com.sigea.teacherworkspace.dto;

import java.util.List;

/**
 * Answer of {@code GET /api/v1/assignments/{id}/students}: the assignment and the students
 * enrolled in its group. The field names are part of the public API.
 */
public record AssignmentStudentsResponse(AssignmentView assignment, List<StudentView> students) {
}
