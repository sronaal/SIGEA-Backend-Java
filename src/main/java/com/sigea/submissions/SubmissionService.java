package com.sigea.submissions;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.activities.Activity;
import com.sigea.activities.ActivityService;
import com.sigea.common.exception.ApiException;
import com.sigea.teacherworkspace.TeacherAssignmentGuard;
import com.sigea.teacherworkspace.dto.ActivityHeaderView;
import com.sigea.teacherworkspace.dto.ActivitySubmissionsResponse;
import com.sigea.teacherworkspace.dto.GradeSubmissionRequest;
import com.sigea.teacherworkspace.dto.SubmissionView;

/**
 * Delivery reading and grading of the teacher workspace (specification §8.4, RF-09). The professor
 * lists the deliveries of its own activities and grades each one with a grade and a feedback. The
 * ownership chain {@code submission -> activity -> assignment} is resolved before every operation,
 * and a foreign or unknown resource always answers 404.
 */
@Service
public class SubmissionService {

    private static final String SUBMISSION_NOT_FOUND_MESSAGE = "The delivery was not found.";

    private final SubmissionRepository submissionRepository;
    private final ActivityService activityService;

    public SubmissionService(SubmissionRepository submissionRepository, ActivityService activityService) {
        this.submissionRepository = submissionRepository;
        this.activityService = activityService;
    }

    /**
     * @param activityId the activity of the route
     * @param professorId the professor of the session
     * @return the activity and its deliveries, ordered by student last name
     * @throws ApiException a 404 when the activity is unknown or belongs to another professor
     */
    @Transactional(readOnly = true)
    public ActivitySubmissionsResponse submissionsOf(Long activityId, Long professorId) {
        Activity activity = activityService.requireOwned(activityId, professorId);
        List<SubmissionView> submissions = submissionRepository.findByActivityIdWithStudent(activityId).stream()
                .map(SubmissionService::toView)
                .toList();
        return new ActivitySubmissionsResponse(
                new ActivityHeaderView(activity.getId(), activity.getTitulo(), activity.getFechaLimite()),
                submissions);
    }

    /**
     * Grades a delivery of the professor with a grade and a feedback.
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
        submission.grade(request.grade(), request.feedback());
        return toView(submission);
    }

    static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                SUBMISSION_NOT_FOUND_MESSAGE);
    }

    /** Derives the state of a delivery from its grade: a grade means {@code CALIFICADA}. */
    static SubmissionView toView(Submission submission) {
        SubmissionStatus status = submission.getNota() == null ? SubmissionStatus.ENTREGADA
                : SubmissionStatus.CALIFICADA;
        String studentName = submission.getStudent().getNombres() + " " + submission.getStudent().getApellidos();
        return new SubmissionView(submission.getId(), submission.getStudent().getId(), studentName,
                submission.getFechaEntrega(), submission.getContenido(), status, submission.getNota(),
                submission.getObservacion());
    }

}
