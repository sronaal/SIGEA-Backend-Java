package com.sigea.guardianaccess.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.sigea.academic.service.AcademicAverageCalculator;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.ActiveEnrollment;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.ActivityItem;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.AttendanceTotals;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.WeightedAverage;
import com.sigea.guardianaccess.dto.AttendanceStatus;
import com.sigea.guardianaccess.dto.AverageStatus;
import com.sigea.guardianaccess.dto.GuardianProfileResponse;
import com.sigea.guardianaccess.dto.SubmissionStatus;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;

/**
 * Builds the read-only academic profile of a student for the guardian portal (specification
 * §9.8 and §10). Every figure comes from the {@link GuardianProfileReadRepository} aggregates; a
 * metric that cannot be computed is reported as {@code null} plus an {@code UNAVAILABLE} status
 * instead of an invented value.
 *
 * <p>Rules of §10.2: the general average is {@code SUM(nota * ponderacion) / SUM(ponderacion)}
 * over the graded assessments only (ungraded assessments are excluded from the provisional
 * average), it is {@code DEFINITIVE} only when every required assessment is graded and the
 * active weights add up to 100%, and it is {@code PROVISIONAL} otherwise. {@code JUSTIFICADO} and
 * {@code TARDE} count as attended.
 */
@Service
public class GuardianProfileService {

    private final GuardianProfileReadRepository readRepository;
    private final StudentRepository studentRepository;

    public GuardianProfileService(GuardianProfileReadRepository readRepository,
            StudentRepository studentRepository) {
        this.readRepository = readRepository;
        this.studentRepository = studentRepository;
    }

    /**
     * @param estudianteId the student the validated session is bound to; it never comes from the
     *        client
     * @param expiresAt the expiration of the validated session
     * @return the profile of the student, with real metrics or {@code UNAVAILABLE} placeholders
     */
    @Transactional(readOnly = true)
    public GuardianProfileResponse buildProfile(Long estudianteId, Instant expiresAt) {
        Student student = studentRepository.findById(estudianteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        GuardianProfileResponse.StudentView studentView = new GuardianProfileResponse.StudentView(
                student.getNombres(), student.getApellidos(), student.getTipoDocumento().name(),
                student.getNumeroDocumento());
        GuardianProfileResponse.SessionView sessionView = new GuardianProfileResponse.SessionView(expiresAt);

        Optional<ActiveEnrollment> enrollment = readRepository.findActiveEnrollment(estudianteId);
        if (enrollment.isEmpty()) {
            return new GuardianProfileResponse(studentView, emptyEnrollment(), unavailableMetrics(), List.of(),
                    sessionView);
        }
        ActiveEnrollment active = enrollment.orElseThrow();
        return new GuardianProfileResponse(studentView,
                new GuardianProfileResponse.EnrollmentView(active.academicYear(), active.grade(), active.group(),
                        active.period()),
                metrics(estudianteId, active.groupId()),
                activities(estudianteId, active.groupId()),
                sessionView);
    }

    private GuardianProfileResponse.MetricsView metrics(Long estudianteId, Long groupId) {
        WeightedAverage weighted = readRepository.weightedAverage(estudianteId, groupId);
        BigDecimal generalAverage = AcademicAverageCalculator.weightedAverage(weighted.weightedSum(),
                weighted.ponderationSum());
        AverageStatus averageStatus = guardianStatus(AcademicAverageCalculator.status((int) weighted.gradedCount(),
                (int) weighted.requiredCount(), weighted.totalPonderation().intValue()));

        AttendanceTotals attendance = readRepository.attendanceTotals(estudianteId, groupId);
        Integer attendancePercentage = null;
        AttendanceStatus attendanceStatus = AttendanceStatus.UNAVAILABLE;
        if (attendance.total() > 0) {
            attendancePercentage = BigDecimal.valueOf(100)
                    .multiply(BigDecimal.valueOf(attendance.attended()))
                    .divide(BigDecimal.valueOf(attendance.total()), 0, RoundingMode.HALF_UP)
                    .intValue();
            attendanceStatus = AttendanceStatus.AVAILABLE;
        }

        return new GuardianProfileResponse.MetricsView(generalAverage, averageStatus, attendancePercentage,
                attendanceStatus);
    }

    private static AverageStatus guardianStatus(com.sigea.academic.AverageStatus status) {
        return switch (status) {
            case DEFINITIVE -> AverageStatus.DEFINITIVE;
            case PROVISIONAL -> AverageStatus.PROVISIONAL;
            case UNAVAILABLE -> AverageStatus.UNAVAILABLE;
        };
    }

    private List<GuardianProfileResponse.ActivityView> activities(Long estudianteId, Long groupId) {
        return readRepository.publishedActivities(estudianteId, groupId).stream()
                .map(this::toActivityView)
                .toList();
    }

    private GuardianProfileResponse.ActivityView toActivityView(ActivityItem item) {
        return new GuardianProfileResponse.ActivityView(item.subject(), item.title(), item.dueDate(),
                submissionStatus(item).name());
    }

    private SubmissionStatus submissionStatus(ActivityItem item) {
        if (item.submissionId() == null) {
            return SubmissionStatus.PENDIENTE;
        }
        return item.submissionGrade() == null ? SubmissionStatus.ENTREGADA : SubmissionStatus.CALIFICADA;
    }

    private GuardianProfileResponse.EnrollmentView emptyEnrollment() {
        return new GuardianProfileResponse.EnrollmentView(null, null, null, null);
    }

    private GuardianProfileResponse.MetricsView unavailableMetrics() {
        return new GuardianProfileResponse.MetricsView(null, AverageStatus.UNAVAILABLE, null,
                AttendanceStatus.UNAVAILABLE);
    }

}
