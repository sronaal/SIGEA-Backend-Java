package com.sigea.teacherworkspace;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.AcademicAverageCalculator;
import com.sigea.academic.AcademicGroup;
import com.sigea.academic.AverageStatus;
import com.sigea.academic.TeacherAssignment;
import com.sigea.teacherworkspace.TeacherWorkspaceReadRepository.AssignmentSummary;
import com.sigea.teacherworkspace.TeacherWorkspaceReadRepository.StudentSummary;
import com.sigea.teacherworkspace.dto.AssignmentStudentsResponse;
import com.sigea.teacherworkspace.dto.AssignmentView;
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

    private final TeacherWorkspaceReadRepository readRepository;
    private final TeacherAssignmentGuard assignmentGuard;

    public TeacherWorkspaceService(TeacherWorkspaceReadRepository readRepository,
            TeacherAssignmentGuard assignmentGuard) {
        this.readRepository = readRepository;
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

    private static TeacherAssignmentView toView(AssignmentSummary summary) {
        return new TeacherAssignmentView(summary.assignmentId(), summary.subject(), summary.grade(),
                summary.group(), summary.academicYear(), summary.period(), summary.studentCount());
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
