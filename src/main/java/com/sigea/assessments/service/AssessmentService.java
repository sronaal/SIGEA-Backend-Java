package com.sigea.assessments.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.service.TeacherAssignmentGuard;
import com.sigea.assessments.Assessment;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.common.exception.ApiException;
import com.sigea.teacherworkspace.dto.AssessmentCreateRequest;
import com.sigea.teacherworkspace.dto.AssessmentView;

/**
 * Assessment writing of the teacher workspace (specification §8.1, §10.2, RF-10 and RF-11). The
 * professor creates the assessments of its own assignments and the sum of the active weights of an
 * assignment never exceeds 100 %. The check and the insert share one transaction, so a rejected
 * creation leaves no row behind.
 */
@Service
public class AssessmentService {

    /** The full weight of an assignment: the active assessments must not add up to more. */
    static final int FULL_WEIGHT = 100;

    static final String WEIGHT_LIMIT_EXCEEDED = "WEIGHT_LIMIT_EXCEEDED";
    private static final String WEIGHT_LIMIT_MESSAGE =
            "The active weight of the assignment cannot exceed 100 percent.";

    private final AssessmentRepository assessmentRepository;
    private final TeacherAssignmentGuard assignmentGuard;

    public AssessmentService(AssessmentRepository assessmentRepository, TeacherAssignmentGuard assignmentGuard) {
        this.assessmentRepository = assessmentRepository;
        this.assignmentGuard = assignmentGuard;
    }

    /**
     * Creates an assessment of the professor when the active weights of the assignment still have
     * room for its weight.
     *
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @param request the assessment to create
     * @return the created assessment, active by default
     * @throws ApiException a 404 when the assignment is unknown or belongs to another professor,
     *         and a 409 when the active weights would exceed 100 %
     */
    @Transactional
    public AssessmentView create(Long assignmentId, Long professorId, AssessmentCreateRequest request) {
        TeacherAssignment assignment = assignmentGuard.requireOwned(assignmentId, professorId);
        int activeWeight = assessmentRepository.findByAssignmentIdAndActivaTrue(assignmentId).stream()
                .mapToInt(Assessment::getPonderacion)
                .sum();
        if (activeWeight + request.weight() > FULL_WEIGHT) {
            throw new ApiException(HttpStatus.CONFLICT, WEIGHT_LIMIT_EXCEEDED, WEIGHT_LIMIT_MESSAGE);
        }
        Assessment assessment = assessmentRepository.save(
                new Assessment(assignment, request.name(), request.weight(), request.period(), true));
        return toView(assessment);
    }

    static AssessmentView toView(Assessment assessment) {
        return new AssessmentView(assessment.getId(), assessment.getNombre(), assessment.getPonderacion(),
                assessment.getPeriodo(), assessment.isActiva());
    }

}
