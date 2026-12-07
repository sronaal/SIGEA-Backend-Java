package com.sigea.teacherworkspace.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.AcademicGroup;
import com.sigea.academic.AverageStatus;
import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.service.AcademicAverageCalculator;
import com.sigea.academic.service.TeacherAssignmentGuard;
import com.sigea.activities.ActivityStatus;
import com.sigea.activities.ActivityType;
import com.sigea.assessments.Assessment;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.common.exception.ApiException;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.ActivitySummary;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.AssessmentSummary;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.AssignmentSummary;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.GradeRecord;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.StudentSummary;
import com.sigea.teacherworkspace.dto.ActivityView;
import com.sigea.teacherworkspace.dto.AssessmentGradesResponse;
import com.sigea.teacherworkspace.dto.AssessmentView;
import com.sigea.teacherworkspace.dto.AssignmentActivitiesResponse;
import com.sigea.teacherworkspace.dto.AssignmentAssessmentsResponse;
import com.sigea.teacherworkspace.dto.AssignmentStudentsResponse;
import com.sigea.teacherworkspace.dto.AssignmentView;
import com.sigea.teacherworkspace.dto.GradeRecordView;
import com.sigea.teacherworkspace.dto.StudentView;
import com.sigea.teacherworkspace.dto.TeacherAssignmentView;
import com.sigea.teacherworkspace.dto.TeacherAssignmentsResponse;

/**
 * The classroom of the teacher (specification §7.2 and §9.3): its own teaching assignments and
 * the students enrolled in them. The professor of the session always comes from the token, and
 * every teaching assignment passes through the {@link TeacherAssignmentGuard}.
 */
@Service
public class TeacherWorkspaceService {

    private static final String ASSESSMENT_NOT_FOUND_MESSAGE = "The assessment was not found.";

    private final TeacherWorkspaceReadRepository readRepository;
    private final AssessmentRepository assessmentRepository;
    private final TeacherAssignmentGuard assignmentGuard;

    public TeacherWorkspaceService(TeacherWorkspaceReadRepository readRepository,
            AssessmentRepository assessmentRepository, TeacherAssignmentGuard assignmentGuard) {
        this.readRepository = readRepository;
        this.assessmentRepository = assessmentRepository;
        this.assignmentGuard = assignmentGuard;
    }

    /**
     * @param professorId the professor of the session
     * @return the teaching assignments of the professor, and only those
     */
    @Transactional(readOnly = true)
    public TeacherAssignmentsResponse assignmentsOf(Long professorId) {
        List<TeacherAssignmentView> assignments = readRepository.assignmentsOf(professorId).stream()
                .map(TeacherWorkspaceService::toView)
                .toList();
        return new TeacherAssignmentsResponse(assignments);
    }

    /**
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @return the students enrolled in the group of the assignment, with the average and the
     *         attendance of that assignment
     * @throws com.sigea.common.exception.ApiException a 404 when the assignment is not the one of
     *         the professor of the session
     */
    @Transactional(readOnly = true)
    public AssignmentStudentsResponse studentsOf(Long assignmentId, Long professorId) {
        TeacherAssignment assignment = assignmentGuard.requireOwned(assignmentId, professorId);
        AcademicGroup group = assignment.getGroup();
        List<StudentView> students = readRepository.studentsOf(group.getId(), assignmentId).stream()
                .map(TeacherWorkspaceService::toStudentView)
                .toList();
        return new AssignmentStudentsResponse(
                new AssignmentView(assignment.getId(), assignment.getSubject().getNombre(), group.getGrado(),
                        group.getGrupo(), group.getAnioLectivo()),
                students);
    }

    /**
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @param type optional filter: only the activities of that type; rows without a stored type
     *             count as {@link ActivityType#TAREA}, exactly like the view that renders them
     * @return every activity of the assignment, drafts included, ordered by due date and id
     * @throws ApiException a 404 when the assignment is not the one of the professor of the session
     */
    @Transactional(readOnly = true)
    public AssignmentActivitiesResponse activitiesOf(Long assignmentId, Long professorId, ActivityType type) {
        assignmentGuard.requireOwned(assignmentId, professorId);
        List<ActivityView> activities = readRepository.activitiesOf(assignmentId).stream()
                .map(TeacherWorkspaceService::toActivityView)
                .filter(view -> type == null || view.type() == type)
                .toList();
        return new AssignmentActivitiesResponse(assignmentId, activities);
    }

    /**
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @return every assessment of the assignment and the accumulated weight of the active ones
     * @throws ApiException a 404 when the assignment is not the one of the professor of the session
     */
    @Transactional(readOnly = true)
    public AssignmentAssessmentsResponse assessmentsOf(Long assignmentId, Long professorId) {
        assignmentGuard.requireOwned(assignmentId, professorId);
        List<AssessmentView> assessments = readRepository.assessmentsOf(assignmentId).stream()
                .map(TeacherWorkspaceService::toAssessmentView)
                .toList();
        return new AssignmentAssessmentsResponse(assignmentId, readRepository.activeWeightOf(assignmentId),
                assessments);
    }

    /**
     * @param assessmentId the assessment of the route
     * @param professorId the professor of the session
     * @return the actively enrolled students of the group with their grade, or {@code null} when a
     *         student has none
     * @throws ApiException a 404 when the assessment is unknown or belongs to another professor
     */
    @Transactional(readOnly = true)
    public AssessmentGradesResponse gradesOf(Long assessmentId, Long professorId) {
        Assessment assessment = assessmentRepository.findWithAssignmentById(assessmentId)
                .orElseThrow(TeacherWorkspaceService::assessmentNotFound);
        assignmentGuard.requireOwned(assessment.getAssignment().getId(), professorId);
        List<GradeRecordView> records = readRepository
                .gradeRecordsOf(assessment.getAssignment().getId(), assessmentId).stream()
                .map(TeacherWorkspaceService::toGradeRecordView)
                .toList();
        return new AssessmentGradesResponse(assessmentId, records);
    }

    private static ApiException assessmentNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                ASSESSMENT_NOT_FOUND_MESSAGE);
    }

    private static TeacherAssignmentView toView(AssignmentSummary summary) {
        return new TeacherAssignmentView(summary.assignmentId(), summary.subject(), summary.grade(),
                summary.group(), summary.academicYear(), summary.period(), summary.studentCount());
    }

    private static ActivityView toActivityView(ActivitySummary summary) {
        ActivityType type = summary.type() != null ? ActivityType.valueOf(summary.type()) : ActivityType.TAREA;
        return new ActivityView(summary.activityId(), summary.title(), summary.description(), summary.dueDate(),
                ActivityStatus.valueOf(summary.status()), type, null);
    }

    private static AssessmentView toAssessmentView(AssessmentSummary summary) {
        return new AssessmentView(summary.assessmentId(), summary.name(), summary.weight(), summary.period(),
                summary.active());
    }

    private static GradeRecordView toGradeRecordView(GradeRecord record) {
        return new GradeRecordView(record.studentId(), record.studentName(), record.grade());
    }

    private static StudentView toStudentView(StudentSummary summary) {
        BigDecimal average = AcademicAverageCalculator.weightedAverage(summary.weightedSum(),
                summary.ponderationSum());
        AverageStatus averageStatus = AcademicAverageCalculator.status((int) summary.gradedCount(),
                (int) summary.requiredCount(), summary.totalPonderation().intValue());
        return new StudentView(summary.studentId(), summary.nombres(), summary.apellidos(),
                summary.tipoDocumento(), summary.numeroDocumento(), average, averageStatus,
                attendancePercentage(summary.attendanceTotal(), summary.attendanceAttended()));
    }

    /** @return the percentage of attended sessions, or {@code null} without attendance records */
    private static Integer attendancePercentage(long total, long attended) {
        if (total <= 0) {
            return null;
        }
        return BigDecimal.valueOf(100).multiply(BigDecimal.valueOf(attended))
                .divide(BigDecimal.valueOf(total), 0, RoundingMode.HALF_UP)
                .intValue();
    }

}
