package com.sigea.academic.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.repository.TeacherAssignmentRepository;
import com.sigea.activities.repository.ActivityRepository;
import com.sigea.assessments.Assessment;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.common.exception.ApiException;

/**
 * The single 100 % weight budget of a teaching assignment (specification §10.2): the active
 * assessments and the weighted activities share one budget, so the sum of both can never exceed
 * 100 %. Every academic write that grows the budget goes through this service instead of checking
 * only its own table.
 *
 * <p>The check takes a pessimistic write lock on the assignment before summing, inside the
 * caller's transaction, so two concurrent creations of the same assignment are serialized: the
 * second one waits, re-reads the already committed weight and is rejected when it would overflow.
 * The callers run with {@code READ_COMMITTED} so the re-read sees the rows committed by the other
 * transaction while the lock is held.
 */
@Service
public class WeightBudgetService {

    /** The full weight of an assignment: the active assessments plus the activities must not exceed it. */
    public static final int FULL_WEIGHT = 100;

    /** The error code of a creation that would push the assignment over its 100 % budget. */
    public static final String WEIGHT_LIMIT_EXCEEDED = "WEIGHT_LIMIT_EXCEEDED";

    private static final String WEIGHT_LIMIT_MESSAGE =
            "The active weight of the assignment cannot exceed 100 percent.";

    private final TeacherAssignmentRepository teacherAssignmentRepository;
    private final AssessmentRepository assessmentRepository;
    private final ActivityRepository activityRepository;
    private final TeacherAssignmentGuard assignmentGuard;

    public WeightBudgetService(TeacherAssignmentRepository teacherAssignmentRepository,
            AssessmentRepository assessmentRepository, ActivityRepository activityRepository,
            TeacherAssignmentGuard assignmentGuard) {
        this.teacherAssignmentRepository = teacherAssignmentRepository;
        this.assessmentRepository = assessmentRepository;
        this.activityRepository = activityRepository;
        this.assignmentGuard = assignmentGuard;
    }

    /**
     * Locks the assignment, resolves its ownership and rejects the creation when the current
     * weight plus the new one would exceed 100 %.
     *
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @param newWeight the weight the caller is about to add
     * @return the locked assignment, ready to be used as the parent of the new row
     * @throws ApiException a 404 {@code RESOURCE_NOT_FOUND} when the assignment is unknown or
     *         belongs to another professor, and a 409 {@code WEIGHT_LIMIT_EXCEEDED} when the
     *         shared budget would overflow
     */
    @Transactional
    public TeacherAssignment requireRoom(Long assignmentId, Long professorId, int newWeight) {
        teacherAssignmentRepository.findByIdForUpdate(assignmentId);
        TeacherAssignment assignment = assignmentGuard.requireOwned(assignmentId, professorId);
        int currentWeight = activeAssessmentWeight(assignmentId) + activityWeight(assignmentId);
        if (currentWeight + newWeight > FULL_WEIGHT) {
            throw new ApiException(HttpStatus.CONFLICT, WEIGHT_LIMIT_EXCEEDED, WEIGHT_LIMIT_MESSAGE);
        }
        return assignment;
    }

    private int activeAssessmentWeight(Long assignmentId) {
        return assessmentRepository.findByAssignmentIdAndActivaTrue(assignmentId).stream()
                .mapToInt(Assessment::getPonderacion)
                .sum();
    }

    private int activityWeight(Long assignmentId) {
        Long sum = activityRepository.sumPonderacionByAssignmentId(assignmentId);
        return sum == null ? 0 : sum.intValue();
    }

}
