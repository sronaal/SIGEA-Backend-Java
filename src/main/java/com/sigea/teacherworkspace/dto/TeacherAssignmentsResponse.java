package com.sigea.teacherworkspace.dto;

import java.util.List;

/**
 * Answer of {@code GET /api/v1/teachers/me/assignments}: the teaching assignments of the
 * professor of the session. The field names are part of the public API.
 */
public record TeacherAssignmentsResponse(List<TeacherAssignmentView> assignments) {
}
