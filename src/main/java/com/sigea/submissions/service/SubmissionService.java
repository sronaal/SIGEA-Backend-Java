package com.sigea.submissions.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.repository.EnrollmentRepository;
import com.sigea.academic.EnrollmentStatus;
import com.sigea.academic.service.TeacherAssignmentGuard;
import com.sigea.activities.Activity;
import com.sigea.activities.ActivityType;
import com.sigea.activities.service.ActivityService;
import com.sigea.common.exception.ApiException;
import com.sigea.files.FileEntity;
import com.sigea.files.SubmissionFile;
import com.sigea.files.dto.FileMetadata;
import com.sigea.files.repository.SubmissionFileRepository;
import com.sigea.students.Student;
import com.sigea.submissions.Submission;
import com.sigea.submissions.SubmissionStatus;
import com.sigea.submissions.repository.SubmissionRepository;
import com.sigea.teacherworkspace.dto.ActivityHeaderView;
import com.sigea.teacherworkspace.dto.ActivitySubmissionsResponse;
import com.sigea.teacherworkspace.dto.GradeSubmissionRequest;
import com.sigea.teacherworkspace.dto.SubmissionView;
import com.sigea.users.repository.UserAccountRepository;

/**
 * Delivery reading and grading of the teacher workspace (specification §8.4, RF-09). The professor
 * lists the deliveries of its own activities and grades each one with a grade and a feedback. The
 * ownership chain {@code submission -> activity -> assignment} is resolved before every operation,
 * and a foreign or unknown resource always answers 404. Each delivery carries its attachments and
 * the audit of its grading; every actively enrolled student appears in the list, with state
 * {@code PENDIENTE} while it has no delivery row.
 */
@Service
public class SubmissionService {

    private static final String SUBMISSION_NOT_FOUND_MESSAGE = "The delivery was not found.";

    private final SubmissionRepository submissionRepository;
    private final SubmissionFileRepository submissionFileRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserAccountRepository userAccountRepository;
    private final ActivityService activityService;

    public SubmissionService(SubmissionRepository submissionRepository,
            SubmissionFileRepository submissionFileRepository, EnrollmentRepository enrollmentRepository,
            UserAccountRepository userAccountRepository, ActivityService activityService) {
        this.submissionRepository = submissionRepository;
        this.submissionFileRepository = submissionFileRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.userAccountRepository = userAccountRepository;
        this.activityService = activityService;
    }

    /**
     * @param activityId the activity of the route
     * @param professorId the professor of the session
     * @return the activity and its deliveries with their attachments: every actively enrolled
     *         student first (ordered by last name), plus deliveries of students no longer enrolled
     * @throws ApiException a 404 when the activity is unknown or belongs to another professor
     */
    @Transactional(readOnly = true)
    public ActivitySubmissionsResponse submissionsOf(Long activityId, Long professorId) {
        Activity activity = activityService.requireOwned(activityId, professorId);
        List<Submission> submissions = submissionRepository.findByActivityIdWithStudent(activityId);
        Map<Long, List<FileMetadata>> filesBySubmission = filesBySubmission(submissions);

        Map<Long, Submission> deliveryByStudent = submissions.stream()
                .collect(Collectors.toMap(submission -> submission.getStudent().getId(), submission -> submission,
                        (first, second) -> first));
        List<SubmissionView> views = new ArrayList<>();
        // Every actively enrolled student appears, so the grading session can show who has not
        // delivered yet (state PENDIENTE, no delivery row).
        for (Student student : enrollmentRepository.findStudentsByGroupAndStatus(
                activity.getAssignment().getGroup().getId(), EnrollmentStatus.ACTIVA)) {
            Submission delivery = deliveryByStudent.remove(student.getId());
            views.add(delivery != null
                    ? toView(delivery, filesBySubmission.getOrDefault(delivery.getId(), List.of()))
                    : pendingView(student));
        }
        // Deliveries of students without an active enrollment keep their place at the end, so an
        // existing row is never dropped from the professor's list.
        for (Submission delivery : deliveryByStudent.values()) {
            views.add(toView(delivery, filesBySubmission.getOrDefault(delivery.getId(), List.of())));
        }
        return new ActivitySubmissionsResponse(
                new ActivityHeaderView(activity.getId(), activity.getTitulo(), activity.getFechaLimite(),
                        activity.getTipo() != null ? activity.getTipo() : ActivityType.TAREA),
                views);
    }

    /**
     * Grades a delivery of the professor with a grade and a feedback. Grading an already graded
     * delivery keeps working and refreshes the audit fields.
     *
     * @param submissionId the delivery of the route
     * @param professorId the professor of the session
     * @param request the grade and the feedback
     * @return the graded delivery
     * @throws ApiException a 404 when the delivery is unknown or belongs to another professor
     */
    @Transactional
    public SubmissionView grade(Long submissionId, Long professorId, GradeSubmissionRequest request) {
        Submission submission = submissionRepository.findById(submissionId).orElseThrow(SubmissionService::notFound);
        activityService.requireOwned(submission.getActivity().getId(), professorId);
        submission.grade(request.grade(), request.feedback(), professorId);
        return toView(submission, filesOf(submissionId));
    }

    static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                SUBMISSION_NOT_FOUND_MESSAGE);
    }

    private Map<Long, List<FileMetadata>> filesBySubmission(List<Submission> submissions) {
        if (submissions.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = submissions.stream().map(Submission::getId).toList();
        return submissionFileRepository.findWithFileBySubmissionIds(ids).stream()
                .collect(Collectors.groupingBy(attachment -> attachment.getSubmission().getId(),
                        Collectors.mapping(attachment -> toMetadata(attachment.getFile()),
                                Collectors.toList())));
    }

    private List<FileMetadata> filesOf(Long submissionId) {
        return submissionFileRepository.findFilesBySubmissionId(submissionId).stream()
                .map(SubmissionService::toMetadata)
                .toList();
    }

    private static FileMetadata toMetadata(FileEntity file) {
        return new FileMetadata(file.getId(), file.getNombreOriginal(), file.getMimeType(),
                file.getTamanoBytes(), file.getCreadoEn());
    }

    /** Derives the state of a delivery from its grade: a grade means {@code CALIFICADA}. */
    private SubmissionView toView(Submission submission, List<FileMetadata> files) {
        SubmissionStatus status = submission.getNota() == null ? SubmissionStatus.ENTREGADA
                : SubmissionStatus.CALIFICADA;
        String studentName = submission.getStudent().getNombres() + " " + submission.getStudent().getApellidos();
        return new SubmissionView(submission.getId(), submission.getStudent().getId(), studentName,
                submission.getFechaEntrega(), submission.getContenido(), status, submission.getNota(),
                submission.getObservacion(), files, submission.getCalificadoEn(), submission.getCalificadoPor(),
                displayNameOf(submission.getCalificadoPor()));
    }

    /** An enrolled student without a delivery row: visible in the grading session, not gradeable. */
    private static SubmissionView pendingView(Student student) {
        String studentName = student.getNombres() + " " + student.getApellidos();
        return new SubmissionView(null, student.getId(), studentName, null, null, SubmissionStatus.PENDIENTE,
                null, null, List.of(), null, null, null);
    }

    /**
     * @param accountId the account behind {@code gradedBy}, or {@code null}
     * @return the readable name of the professor that graded: names and last names, falling back to
     *         the e-mail when the account carries no name
     */
    private String displayNameOf(Long accountId) {
        if (accountId == null) {
            return null;
        }
        return userAccountRepository.findById(accountId).map(account -> {
            String name = (safe(account.getNombres()) + " " + safe(account.getApellidos())).trim();
            return name.isBlank() ? account.getCorreo() : name;
        }).orElse(null);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

}
