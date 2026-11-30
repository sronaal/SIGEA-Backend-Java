package com.sigea.studentportal.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.sigea.auth.AuthenticatedActor;
import com.sigea.common.exception.ApiException;
import com.sigea.security.RestAccessDeniedHandler;
import com.sigea.studentportal.dto.StudentActivitiesResponse;
import com.sigea.studentportal.dto.StudentAttendanceResponse;
import com.sigea.studentportal.dto.StudentDashboardResponse;
import com.sigea.studentportal.dto.StudentGradesResponse;
import com.sigea.studentportal.dto.StudentProfileResponse;
import com.sigea.studentportal.dto.StudentSubmissionsResponse;
import com.sigea.studentportal.dto.SubmissionCreateRequest;
import com.sigea.studentportal.dto.SubmissionUpdateRequest;
import com.sigea.studentportal.service.StudentPortalService;

import jakarta.validation.Valid;

/**
 * The portal of the student: its own academic read-model and the delivery of a published
 * activity. The student always comes from the validated token ({@code AuthenticatedActor}), never
 * from a parameter of the request; a token without the student link is forbidden.
 */
@RestController
public class StudentPortalController {

    private final StudentPortalService studentPortalService;

    public StudentPortalController(StudentPortalService studentPortalService) {
        this.studentPortalService = studentPortalService;
    }

    /** The identity of the student and its active enrollment. */
    @GetMapping("/api/v1/students/me")
    public ResponseEntity<StudentProfileResponse> profile(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(studentPortalService.profile(studentId(jwt)));
    }

    /** The real metrics of the student, its next activities and its latest grades. */
    @GetMapping("/api/v1/students/me/dashboard")
    public ResponseEntity<StudentDashboardResponse> dashboard(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(studentPortalService.dashboard(studentId(jwt)));
    }

    /** The general average and the breakdown by subject. */
    @GetMapping("/api/v1/students/me/grades")
    public ResponseEntity<StudentGradesResponse> grades(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(studentPortalService.grades(studentId(jwt)));
    }

    /** Only the published activities of the groups of the student. */
    @GetMapping("/api/v1/students/me/activities")
    public ResponseEntity<StudentActivitiesResponse> activities(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(studentPortalService.activities(studentId(jwt)));
    }

    /** The deliveries of the student. */
    @GetMapping("/api/v1/students/me/submissions")
    public ResponseEntity<StudentSubmissionsResponse> submissions(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(studentPortalService.submissions(studentId(jwt)));
    }

    /** The attendance records of the student and its real percentage. */
    @GetMapping("/api/v1/students/me/attendance")
    public ResponseEntity<StudentAttendanceResponse> attendance(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(studentPortalService.attendance(studentId(jwt)));
    }

    /** Registers the delivery of a published activity of the student. */
    @PostMapping("/api/v1/activities/{id}/submissions")
    public ResponseEntity<StudentSubmissionsResponse.SubmissionView> submit(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long activityId,
            @Valid @RequestBody SubmissionCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(studentPortalService.submit(activityId, studentId(jwt), request));
    }

    /** Replaces the content and/or the file reference of a delivery that is not graded yet. */
    @PatchMapping("/api/v1/students/me/deliveries/{submissionId}")
    public ResponseEntity<StudentSubmissionsResponse.SubmissionView> resubmit(@AuthenticationPrincipal Jwt jwt,
            @PathVariable Long submissionId, @Valid @RequestBody SubmissionUpdateRequest request) {
        return ResponseEntity.ok(studentPortalService.resubmit(submissionId, studentId(jwt), request));
    }

    private static Long studentId(Jwt jwt) {
        AuthenticatedActor actor = AuthenticatedActor.from(jwt);
        if (actor.estudianteId() == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, RestAccessDeniedHandler.ACCESS_DENIED,
                    "A student session is required.");
        }
        return actor.estudianteId();
    }

}
