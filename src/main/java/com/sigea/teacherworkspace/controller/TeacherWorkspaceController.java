package com.sigea.teacherworkspace.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sigea.activities.ActivityType;
import com.sigea.activities.service.ActivityService;
import com.sigea.assessments.service.AssessmentService;
import com.sigea.attendance.service.AttendanceService;
import com.sigea.auth.AuthenticatedActor;
import com.sigea.grades.service.GradeService;
import com.sigea.submissions.service.SubmissionService;
import com.sigea.teacherworkspace.service.TeacherWorkspaceService;
import com.sigea.teacherworkspace.dto.ActivityCreateRequest;
import com.sigea.teacherworkspace.dto.ActivitySubmissionsResponse;
import com.sigea.teacherworkspace.dto.ActivityView;
import com.sigea.teacherworkspace.dto.AssessmentCreateRequest;
import com.sigea.teacherworkspace.dto.AssessmentGradesResponse;
import com.sigea.teacherworkspace.dto.AssessmentView;
import com.sigea.teacherworkspace.dto.AssignmentActivitiesResponse;
import com.sigea.teacherworkspace.dto.AssignmentAssessmentsResponse;
import com.sigea.teacherworkspace.dto.AssignmentStudentsResponse;
import com.sigea.teacherworkspace.dto.AttendanceResponse;
import com.sigea.teacherworkspace.dto.AttendanceUpsertRequest;
import com.sigea.teacherworkspace.dto.GradeBatchRequest;
import com.sigea.teacherworkspace.dto.GradeBatchResponse;
import com.sigea.teacherworkspace.dto.GradeSubmissionRequest;
import com.sigea.teacherworkspace.dto.GradebookResponse;
import com.sigea.teacherworkspace.dto.SubmissionView;
import com.sigea.teacherworkspace.dto.TeacherAssignmentsResponse;

import jakarta.validation.Valid;

/**
 * The classroom of the teacher: its own teaching assignments, the students of one of them, the
 * attendance of a session and the academic writing of its assignments (activities, deliveries,
 * assessments and grades). The professor always comes from the validated token, never from a
 * parameter of the request.
 */
@RestController
@RequestMapping("/api/v1")
public class TeacherWorkspaceController {

    private final TeacherWorkspaceService teacherWorkspaceService;
    private final AttendanceService attendanceService;
    private final ActivityService activityService;
    private final SubmissionService submissionService;
    private final AssessmentService assessmentService;
    private final GradeService gradeService;

    public TeacherWorkspaceController(TeacherWorkspaceService teacherWorkspaceService,
            AttendanceService attendanceService, ActivityService activityService,
            SubmissionService submissionService, AssessmentService assessmentService, GradeService gradeService) {
        this.teacherWorkspaceService = teacherWorkspaceService;
        this.attendanceService = attendanceService;
        this.activityService = activityService;
        this.submissionService = submissionService;
        this.assessmentService = assessmentService;
        this.gradeService = gradeService;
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

    /** The unified gradebook of one of the assignments of the professor: columns, rows and totals. */
    @GetMapping("/assignments/{id}/gradebook")
    public ResponseEntity<GradebookResponse> gradebook(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long assignmentId) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.ok(teacherWorkspaceService.gradebook(assignmentId, actor.usuarioId()));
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

    /** Every activity of one of the assignments of the professor, drafts included; optionally narrowed by type. */
    @GetMapping("/assignments/{id}/activities")
    public ResponseEntity<AssignmentActivitiesResponse> activities(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long assignmentId,
            @RequestParam(value = "type", required = false) ActivityType type) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.ok(teacherWorkspaceService.activitiesOf(assignmentId, actor.usuarioId(), type));
    }

    /** Creates an activity of one of the assignments of the professor. */
    @PostMapping("/assignments/{id}/activities")
    public ResponseEntity<ActivityView> createActivity(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long assignmentId,
            @Valid @RequestBody ActivityCreateRequest request) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(activityService.create(assignmentId, actor.usuarioId(), request));
    }

    /** Publishes an activity of the professor; the operation is idempotent. */
    @PatchMapping("/activities/{id}/publish")
    public ResponseEntity<ActivityView> publishActivity(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long activityId) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.ok(activityService.publish(activityId, actor.usuarioId()));
    }

    /** The deliveries of an activity of the professor. */
    @GetMapping("/activities/{id}/submissions")
    public ResponseEntity<ActivitySubmissionsResponse> submissions(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long activityId) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.ok(submissionService.submissionsOf(activityId, actor.usuarioId()));
    }

    /** Grades a delivery of one of the activities of the professor. */
    @PatchMapping("/submissions/{id}/grade")
    public ResponseEntity<SubmissionView> gradeSubmission(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long submissionId,
            @Valid @RequestBody GradeSubmissionRequest request) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.ok(submissionService.grade(submissionId, actor.usuarioId(), request));
    }

    /** Every assessment of one of the assignments of the professor with the accumulated weight. */
    @GetMapping("/assignments/{id}/assessments")
    public ResponseEntity<AssignmentAssessmentsResponse> assessments(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long assignmentId) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.ok(teacherWorkspaceService.assessmentsOf(assignmentId, actor.usuarioId()));
    }

    /** Creates an assessment of one of the assignments of the professor. */
    @PostMapping("/assignments/{id}/assessments")
    public ResponseEntity<AssessmentView> createAssessment(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long assignmentId,
            @Valid @RequestBody AssessmentCreateRequest request) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(assessmentService.create(assignmentId, actor.usuarioId(), request));
    }

    /** The grades of the group in one assessment of the professor; a missing grade is null. */
    @GetMapping("/assessments/{id}/grades")
    public ResponseEntity<AssessmentGradesResponse> grades(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long assessmentId) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        return ResponseEntity.ok(teacherWorkspaceService.gradesOf(assessmentId, actor.usuarioId()));
    }

    /**
     * Records the grades of a group in one assessment: a batch of new grades answers 201, and a
     * batch that updates at least one existing grade answers 200.
     */
    @PostMapping("/assessments/{id}/grades")
    public ResponseEntity<GradeBatchResponse> recordGrades(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long assessmentId,
            @Valid @RequestBody GradeBatchRequest request) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        GradeService.WriteResult result = gradeService.record(assessmentId, actor.usuarioId(), request);
        return ResponseEntity.status(result.updated() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(result.grades());
    }

}
