package com.sigea.assessments.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.service.WeightBudgetService;
import com.sigea.assessments.Assessment;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.teacherworkspace.dto.AssessmentCreateRequest;
import com.sigea.teacherworkspace.dto.AssessmentView;

/**
 * Assessment writing of the teacher workspace (specification §8.1, §10.2, RF-10 and RF-11). The
 * professor creates the assessments of its own assignments and the shared 100 % weight budget of
 * the assignment never overflows. The budget check (which weighs assessments and activities
 * together) and the insert share one {@code READ_COMMITTED} transaction that locks the assignment,
 * so a rejected creation leaves no row behind and two concurrent creations cannot both pass.
 */
@Service
public class AssessmentService {

    private final AssessmentRepository assessmentRepository;
    private final WeightBudgetService weightBudgetService;

    public AssessmentService(AssessmentRepository assessmentRepository, WeightBudgetService weightBudgetService) {
        this.assessmentRepository = assessmentRepository;
        this.weightBudgetService = weightBudgetService;
    }

    /**
     * Creates an assessment of the professor when the shared budget of the assignment still has
     * room for its weight.
     *
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @param request the assessment to create
     * @return the created assessment, active by default
     * @throws com.sigea.common.exception.ApiException a 404 when the assignment is unknown or
     *         belongs to another professor, and a 409 when the shared weights would exceed 100 %
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AssessmentView create(Long assignmentId, Long professorId, AssessmentCreateRequest request) {
        TeacherAssignment assignment = weightBudgetService.requireRoom(assignmentId, professorId, request.weight());
        Assessment assessment = assessmentRepository.save(
                new Assessment(assignment, request.name(), request.weight(), request.period(), true));
        return toView(assessment);
    }

    static AssessmentView toView(Assessment assessment) {
        return new AssessmentView(assessment.getId(), assessment.getNombre(), assessment.getPonderacion(),
                assessment.getPeriodo(), assessment.isActiva());
    }

}
