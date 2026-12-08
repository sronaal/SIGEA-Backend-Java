package com.sigea.activities.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.service.TeacherAssignmentGuard;
import com.sigea.academic.service.WeightBudgetService;
import com.sigea.activities.Activity;
import com.sigea.activities.ActivityType;
import com.sigea.activities.repository.ActivityRepository;
import com.sigea.common.exception.ApiException;
import com.sigea.teacherworkspace.dto.ActivityCreateRequest;
import com.sigea.teacherworkspace.dto.ActivityView;

/**
 * Activity writing of the teacher workspace (specification §8.4, RF-07). The professor creates
 * the activities of its own assignments and publishes them; only {@code PUBLICADA} activities are
 * visible to the students. The ownership chain {@code activity -> assignment} is resolved before
 * every operation, and a foreign or unknown resource always answers 404.
 */
@Service
public class ActivityService {

    private static final String ACTIVITY_NOT_FOUND_MESSAGE = "The activity was not found.";

    private final ActivityRepository activityRepository;
    private final TeacherAssignmentGuard assignmentGuard;
    private final WeightBudgetService weightBudgetService;

    public ActivityService(ActivityRepository activityRepository, TeacherAssignmentGuard assignmentGuard,
            WeightBudgetService weightBudgetService) {
        this.activityRepository = activityRepository;
        this.assignmentGuard = assignmentGuard;
        this.weightBudgetService = weightBudgetService;
    }

    /**
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @param request the activity to create
     * @return the created activity, in the state the professor asked for
     * @throws ApiException a 404 when the assignment is unknown or belongs to another professor,
     *         and a 409 when the shared 100 % budget of the assignment would overflow
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ActivityView create(Long assignmentId, Long professorId, ActivityCreateRequest request) {
        int weight = request.weight() != null ? request.weight() : 0;
        TeacherAssignment assignment = weightBudgetService.requireRoom(assignmentId, professorId, weight);
        ActivityType type = request.type() != null ? request.type() : ActivityType.TAREA;
        Activity activity = new Activity(assignment, request.title(),
                request.description(), request.dueDate(), request.status(), type);
        activity.setPonderacion(request.weight());
        return toView(activityRepository.save(activity));
    }

    /**
     * Publishes an activity of the professor. The operation is idempotent: publishing an already
     * published activity answers 200 again without touching the row.
     *
     * @param activityId the activity of the route
     * @param professorId the professor of the session
     * @return the published activity
     * @throws ApiException a 404 when the activity is unknown or belongs to another professor
     */
    @Transactional
    public ActivityView publish(Long activityId, Long professorId) {
        Activity activity = requireOwned(activityId, professorId);
        activity.publish();
        return toView(activity);
    }

    /**
     * Resolves an activity and enforces its ownership chain {@code activity -> assignment}; the
     * other academic writes resolve their child resources through this method.
     *
     * @param activityId the activity of the route
     * @param professorId the professor of the session
     * @return the activity, only when its assignment belongs to the professor of the session
     * @throws ApiException a 404 when the activity is unknown or belongs to another professor
     */
    @Transactional
    public Activity requireOwned(Long activityId, Long professorId) {
        Activity activity = activityRepository.findWithAssignmentById(activityId)
                .orElseThrow(ActivityService::notFound);
        assignmentGuard.requireOwned(activity.getAssignment().getId(), professorId);
        return activity;
    }

    static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                ACTIVITY_NOT_FOUND_MESSAGE);
    }

    static ActivityView toView(Activity activity) {
        return new ActivityView(activity.getId(), activity.getTitulo(), activity.getDescripcion(),
                activity.getFechaLimite(), activity.getEstado(), activity.getTipo(),
                activity.getPonderacion());
    }

}
