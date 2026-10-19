package com.sigea.teacherworkspace;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sigea.auth.AuthenticatedActor;
import com.sigea.teacherworkspace.dto.AssignmentStudentsResponse;
import com.sigea.teacherworkspace.dto.TeacherAssignmentsResponse;

/**
 * The classroom of the teacher: its own teaching assignments and the students of one of them.
 * The professor always comes from the validated token, never from a parameter of the request.
 */
@RestController
@RequestMapping("/api/v1")
public class TeacherWorkspaceController {

    private final TeacherWorkspaceService teacherWorkspaceService;

    public TeacherWorkspaceController(TeacherWorkspaceService teacherWorkspaceService) {
        this.teacherWorkspaceService = teacherWorkspaceService;
    }

    /** The teaching assignments of the professor of the session. */
    @GetMapping("/teachers/me/assignments")
    public ResponseEntity<TeacherAssignmentsResponse> assignments(@AuthenticationPrincipal Jwt jwt) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.ok(teacherWorkspaceService.assignmentsOf(actor.usuarioId()));
    }

    /** The students enrolled in the group of one of the assignments of the professor. */
    @GetMapping("/assignments/{id}/students")
    public ResponseEntity<AssignmentStudentsResponse> students(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long assignmentId) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.ok(teacherWorkspaceService.studentsOf(assignmentId, actor.usuarioId()));
    }

}
