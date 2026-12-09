package com.sigea.guardianaccess.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.sigea.academic.GradeItem;
import com.sigea.academic.GradeOrigin;
import com.sigea.academic.service.AcademicAverageCalculator;
import com.sigea.academic.service.AcademicAverageCalculator.AverageResult;
import com.sigea.guardianaccess.dto.AttendanceStatus;
import com.sigea.guardianaccess.dto.AverageStatus;
import com.sigea.guardianaccess.dto.GuardianProfileResponse;
import com.sigea.guardianaccess.dto.SubmissionStatus;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.ActiveEnrollment;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.ActivityItem;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.AttendanceTotals;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.GradeItemRow;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;

/**
 * Builds the read-only academic profile of a student for the guardian portal (specification
 * §9.8 and §10). Every figure comes from the {@link GuardianProfileReadRepository}; a metric that
 * cannot be computed is reported as {@code null} plus an {@code UNAVAILABLE} status instead of an
 * invented value.
 *
 * <p>The average is no longer aggregated in SQL: the read-model returns the assessments and the
 * published weighted activities as raw items and {@link AcademicAverageCalculator} computes every
 * figure, so the guardian can never see a number the professor gradebook or the student portal do
 * not see. An ungraded assessment is excluded from the provisional average and an overdue activity
 * without a delivery counts as a resolved zero (DP-2). {@code JUSTIFICADO} and {@code TARDE} count
 * as attended.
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
                    List.of(), sessionView);
        }
        ActiveEnrollment active = enrollment.orElseThrow();
        LocalDate today = LocalDate.now();
        List<GradeItemRow> items = readRepository.gradeItemRowsOf(estudianteId, active.groupId());
        return new GuardianProfileResponse(studentView,
                new GuardianProfileResponse.EnrollmentView(active.academicYear(), active.grade(), active.group(),
                        active.period()),
                metrics(estudianteId, active.groupId(), items, today),
                activities(estudianteId, active.groupId()),
                subjects(items, today),
                sessionView);
    }

    private GuardianProfileResponse.MetricsView metrics(Long estudianteId, Long groupId, List<GradeItemRow> items,
            LocalDate today) {
        AverageResult general = AcademicAverageCalculator.average(itemsOf(items), today);
        AverageStatus averageStatus = guardianStatus(general.status());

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

        return new GuardianProfileResponse.MetricsView(general.average(), averageStatus, attendancePercentage,
                attendanceStatus);
    }

    /** The academic detail of every subject, computed with the same rule as the general average. */
    private List<GuardianProfileResponse.SubjectView> subjects(List<GradeItemRow> items, LocalDate today) {
        Map<Long, List<GradeItemRow>> bySubject = new LinkedHashMap<>();
        for (GradeItemRow item : items) {
            bySubject.computeIfAbsent(item.subjectId(), key -> new ArrayList<>()).add(item);
        }
        return bySubject.values().stream()
                .sorted(Comparator.comparing(rows -> rows.getFirst().subject()))
                .map(rows -> toSubjectView(rows, today))
                .toList();
    }

    private static GuardianProfileResponse.SubjectView toSubjectView(List<GradeItemRow> rows, LocalDate today) {
        List<GuardianProfileResponse.GradeView> grades = rows.stream()
                .map(row -> new GuardianProfileResponse.GradeView(GradeOrigin.valueOf(row.origin()), row.label(),
                        row.weight(), row.grade(), row.dueDate(), submissionStatus(row)))
                .toList();
        AverageResult result = AcademicAverageCalculator.average(itemsOf(rows), today);
        return new GuardianProfileResponse.SubjectView(rows.getFirst().subject(), result.average(),
                guardianStatus(result.status()), grades);
    }

    /** The delivery state the guardian reads: {@code null} for an assessment, never for an activity. */
    private static SubmissionStatus submissionStatus(GradeItemRow row) {
        if (!GradeOrigin.ACTIVIDAD.name().equals(row.origin())) {
            return null;
        }
        if (row.submissionId() == null) {
            return SubmissionStatus.PENDIENTE;
        }
        return row.grade() != null ? SubmissionStatus.CALIFICADA : SubmissionStatus.ENTREGADA;
    }

    /** The delivery state the average rule needs: {@code null} only when the student has no delivery. */
    private static GradeItem toGradeItem(GradeItemRow row) {
        return new GradeItem(row.itemId(), row.label(), GradeOrigin.valueOf(row.origin()), row.weight(),
                row.grade(), itemSubmissionState(row), row.dueDate());
    }

    private static String itemSubmissionState(GradeItemRow row) {
        if (!GradeOrigin.ACTIVIDAD.name().equals(row.origin()) || row.submissionId() == null) {
            return null;
        }
        return row.grade() != null ? SubmissionStatus.CALIFICADA.name() : SubmissionStatus.ENTREGADA.name();
    }

    private static List<GradeItem> itemsOf(List<GradeItemRow> rows) {
        return rows.stream().map(GuardianProfileService::toGradeItem).toList();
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
