package com.sigea.teacherworkspace;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sigea.attendance.AttendanceService;
import com.sigea.auth.AuthenticatedActor;
import com.sigea.teacherworkspace.dto.AssignmentStudentsResponse;
import com.sigea.teacherworkspace.dto.AttendanceResponse;
import com.sigea.teacherworkspace.dto.AttendanceUpsertRequest;
import com.sigea.teacherworkspace.dto.TeacherAssignmentsResponse;

import jakarta.validation.Valid;

/**
 * The classroom of the teacher: its own teaching assignments, the students of one of them and the
 * attendance of a session. The professor always comes from the validated token, never from a
 * parameter of the request.
 */
@RestController
@RequestMapping("/api/v1")
public class TeacherWorkspaceController {

    private final TeacherWorkspaceService teacherWorkspaceService;
    private final AttendanceService attendanceService;

    public TeacherWorkspaceController(TeacherWorkspaceService teacherWorkspaceService,
            AttendanceService attendanceService) {
        this.teacherWorkspaceService = teacherWorkspaceService;
        this.attendanceService = attendanceService;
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

    /** The attendance records of a session of one of the assignments of the professor. */
    @GetMapping("/assignments/{id}/attendance")
    public ResponseEntity<AttendanceResponse> attendance(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long assignmentId,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.ok(attendanceService.ofDate(assignmentId, actor.usuarioId(), date));
    }

    /**
     * Registers the attendance of a session: a new record answers 201, and a batch that updates at
     * least one existing record answers 200.
     */
    @PostMapping("/assignments/{id}/attendance")
    public ResponseEntity<AttendanceResponse> recordAttendance(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long assignmentId,
            @Valid @RequestBody AttendanceUpsertRequest request) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        AttendanceService.WriteResult result = attendanceService.upsert(assignmentId, actor.usuarioId(), request);
        return ResponseEntity.status(result.updated() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(result.attendance());
    }

}
