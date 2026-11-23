package com.sigea.submissions;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.activities.Activity;
import com.sigea.activities.ActivityService;
import com.sigea.common.exception.ApiException;
import com.sigea.files.FileEntity;
import com.sigea.files.SubmissionFile;
import com.sigea.files.dto.FileMetadata;
import com.sigea.files.repository.SubmissionFileRepository;
import com.sigea.teacherworkspace.TeacherAssignmentGuard;
import com.sigea.teacherworkspace.dto.ActivityHeaderView;
import com.sigea.teacherworkspace.dto.ActivitySubmissionsResponse;
import com.sigea.teacherworkspace.dto.GradeSubmissionRequest;
import com.sigea.teacherworkspace.dto.SubmissionView;

/**
 * Delivery reading and grading of the teacher workspace (specification §8.4, RF-09). The professor
 * lists the deliveries of its own activities and grades each one with a grade and a feedback. The
 * ownership chain {@code submission -> activity -> assignment} is resolved before every operation,
 * and a foreign or unknown resource always answers 404. Each delivery carries its attachments and
 * the audit of its grading.
 */
@Service
public class SubmissionService {

    private static final String SUBMISSION_NOT_FOUND_MESSAGE = "The delivery was not found.";

    private final SubmissionRepository submissionRepository;
    private final SubmissionFileRepository submissionFileRepository;
    private final ActivityService activityService;

    public SubmissionService(SubmissionRepository submissionRepository,
            SubmissionFileRepository submissionFileRepository, ActivityService activityService) {
        this.submissionRepository = submissionRepository;
        this.submissionFileRepository = submissionFileRepository;
        this.activityService = activityService;
    }

    /**
     * @param activityId the activity of the route
     * @param professorId the professor of the session
     * @return the activity and its deliveries with their attachments, ordered by student last name
     * @throws ApiException a 404 when the activity is unknown or belongs to another professor
     */
    @Transactional(readOnly = true)
    public ActivitySubmissionsResponse submissionsOf(Long activityId, Long professorId) {
        Activity activity = activityService.requireOwned(activityId, professorId);
        List<Submission> submissions = submissionRepository.findByActivityIdWithStudent(activityId);
        Map<Long, List<FileMetadata>> filesBySubmission = filesBySubmission(submissions);
        List<SubmissionView> views = submissions.stream()
                .map(submission -> toView(submission, filesBySubmission.getOrDefault(submission.getId(), List.of())))
                .toList();
        return new ActivitySubmissionsResponse(
                new ActivityHeaderView(activity.getId(), activity.getTitulo(), activity.getFechaLimite()),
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
    static SubmissionView toView(Submission submission, List<FileMetadata> files) {
        SubmissionStatus status = submission.getNota() == null ? SubmissionStatus.ENTREGADA
                : SubmissionStatus.CALIFICADA;
        String studentName = submission.getStudent().getNombres() + " " + submission.getStudent().getApellidos();
        return new SubmissionView(submission.getId(), submission.getStudent().getId(), studentName,
                submission.getFechaEntrega(), submission.getContenido(), status, submission.getNota(),
                submission.getObservacion(), files, submission.getCalificadoEn(), submission.getCalificadoPor());
    }

}
