package com.sigea.guardianaccess;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.sigea.academic.GradeOrigin;
import com.sigea.guardianaccess.dto.AttendanceStatus;
import com.sigea.guardianaccess.dto.AverageStatus;
import com.sigea.guardianaccess.dto.GuardianProfileResponse;
import com.sigea.guardianaccess.dto.SubmissionStatus;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.ActiveEnrollment;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.ActivityItem;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.AttendanceTotals;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.GradeItemRow;
import com.sigea.guardianaccess.service.GuardianProfileService;
import com.sigea.students.DocumentType;
import com.sigea.students.Student;
import com.sigea.students.StudentStatus;
import com.sigea.students.repository.StudentRepository;

/**
 * Rules of §10.2 applied to the unified items: definitive, provisional and unavailable averages,
 * the exclusion of the ungraded assessments, the weighted activities of the shared budget and the
 * derived activity states. The read-model is mocked, so every figure under test is explicit.
 */
class GuardianProfileServiceTest {

    private static final Long STUDENT_ID = 42L;
    private static final Long GROUP_ID = 7L;
    private static final Long SUBJECT_ID = 3L;
    private static final String SUBJECT = "Matematicas";
    private static final Instant EXPIRES_AT = Instant.parse("2026-10-17T12:10:00Z");

    private final GuardianProfileReadRepository readRepository = mock(GuardianProfileReadRepository.class);
    private final StudentRepository studentRepository = mock(StudentRepository.class);
    private final GuardianProfileService service = new GuardianProfileService(readRepository, studentRepository);

    @Test
    void averageIsDefinitiveWhenEveryRequiredAssessmentIsGradedAndTheWeightsAddUpToOneHundred() {
        givenStudent();
        givenEnrollment();
        givenItems(assessment(100L, "Parcial", 50, "4.0"), assessment(101L, "Taller", 30, "5.0"),
                assessment(102L, "Quiz", 20, "3.5"));
        when(readRepository.attendanceTotals(STUDENT_ID, GROUP_ID)).thenReturn(new AttendanceTotals(5, 4));
        when(readRepository.publishedActivities(STUDENT_ID, GROUP_ID)).thenReturn(List.of());

        GuardianProfileResponse response = service.buildProfile(STUDENT_ID, EXPIRES_AT);

        assertThat(response.metrics().averageStatus()).isEqualTo(AverageStatus.DEFINITIVE);
        assertThat(response.metrics().generalAverage()).isEqualByComparingTo("4.2");
        assertThat(response.metrics().attendancePercentage()).isEqualTo(80);
        assertThat(response.metrics().attendanceStatus()).isEqualTo(AttendanceStatus.AVAILABLE);
        assertThat(response.student().firstName()).isEqualTo("Ana");
        assertThat(response.student().lastName()).isEqualTo("Restrepo");
        assertThat(response.student().documentType()).isEqualTo("CEDULA_CIUDADANIA");
        assertThat(response.enrollment().academicYear()).isEqualTo(2026);
        assertThat(response.enrollment().grade()).isEqualTo("8");
        assertThat(response.enrollment().group()).isEqualTo("A");
        assertThat(response.enrollment().period()).isEqualTo(2);
        assertThat(response.session().expiresAt()).isEqualTo(EXPIRES_AT);
    }

    @Test
    void averageIsProvisionalWhenAnAssessmentIsStillPending() {
        givenStudent();
        givenEnrollment();
        givenItems(assessment(100L, "Parcial", 60, "4.0"), assessment(101L, "Trabajo", 40, null));
        when(readRepository.attendanceTotals(STUDENT_ID, GROUP_ID)).thenReturn(new AttendanceTotals(0, 0));
        when(readRepository.publishedActivities(STUDENT_ID, GROUP_ID)).thenReturn(List.of());

        GuardianProfileResponse response = service.buildProfile(STUDENT_ID, EXPIRES_AT);

        assertThat(response.metrics().averageStatus()).isEqualTo(AverageStatus.PROVISIONAL);
        assertThat(response.metrics().generalAverage()).isEqualByComparingTo("4.0");
        assertThat(response.metrics().attendancePercentage()).isNull();
        assertThat(response.metrics().attendanceStatus()).isEqualTo(AttendanceStatus.UNAVAILABLE);
    }

    @Test
    void averageIsProvisionalWhenTheActiveWeightsDoNotAddUpToOneHundred() {
        givenStudent();
        givenEnrollment();
        givenItems(assessment(100L, "Parcial", 50, "3.6"), assessment(101L, "Trabajo", 40, "3.6"));
        when(readRepository.attendanceTotals(STUDENT_ID, GROUP_ID)).thenReturn(new AttendanceTotals(0, 0));
        when(readRepository.publishedActivities(STUDENT_ID, GROUP_ID)).thenReturn(List.of());

        GuardianProfileResponse response = service.buildProfile(STUDENT_ID, EXPIRES_AT);

        assertThat(response.metrics().averageStatus()).isEqualTo(AverageStatus.PROVISIONAL);
        assertThat(response.metrics().generalAverage()).isEqualByComparingTo("3.6");
    }

    @Test
    void averageIsUnavailableWithoutGradedAssessments() {
        givenStudent();
        givenEnrollment();
        givenItems(assessment(100L, "Parcial", 50, null), assessment(101L, "Trabajo", 50, null));
        when(readRepository.attendanceTotals(STUDENT_ID, GROUP_ID)).thenReturn(new AttendanceTotals(0, 0));
        when(readRepository.publishedActivities(STUDENT_ID, GROUP_ID)).thenReturn(List.of());

        GuardianProfileResponse response = service.buildProfile(STUDENT_ID, EXPIRES_AT);

        assertThat(response.metrics().averageStatus()).isEqualTo(AverageStatus.UNAVAILABLE);
        assertThat(response.metrics().generalAverage()).isNull();
    }

    @Test
    void profileIsUnavailableWithoutActiveEnrollment() {
        givenStudent();
        when(readRepository.findActiveEnrollment(STUDENT_ID)).thenReturn(Optional.empty());

        GuardianProfileResponse response = service.buildProfile(STUDENT_ID, EXPIRES_AT);

        assertThat(response.enrollment().academicYear()).isNull();
        assertThat(response.enrollment().grade()).isNull();
        assertThat(response.enrollment().group()).isNull();
        assertThat(response.enrollment().period()).isNull();
        assertThat(response.metrics().averageStatus()).isEqualTo(AverageStatus.UNAVAILABLE);
        assertThat(response.metrics().generalAverage()).isNull();
        assertThat(response.metrics().attendanceStatus()).isEqualTo(AttendanceStatus.UNAVAILABLE);
        assertThat(response.metrics().attendancePercentage()).isNull();
        assertThat(response.activities()).isEmpty();
        assertThat(response.subjects()).isEmpty();
    }

    @Test
    void theSubjectDetailUsesTheSameRuleAndIncludesTheWeightedActivities() {
        givenStudent();
        givenEnrollment();
        // 60 @ 4.0 and an overdue activity of 40 without a delivery: 240 / 100 = 2.4, definitive.
        givenItems(assessment(100L, "Parcial", 60, "4.0"),
                activity(200L, "Taller vencido", 40, null, null, LocalDate.of(2026, 5, 1)));
        when(readRepository.attendanceTotals(STUDENT_ID, GROUP_ID)).thenReturn(new AttendanceTotals(0, 0));
        when(readRepository.publishedActivities(STUDENT_ID, GROUP_ID)).thenReturn(List.of());

        GuardianProfileResponse response = service.buildProfile(STUDENT_ID, EXPIRES_AT);

        assertThat(response.metrics().generalAverage()).isEqualByComparingTo("2.4");
        assertThat(response.metrics().averageStatus()).isEqualTo(AverageStatus.DEFINITIVE);
        assertThat(response.subjects()).hasSize(1);
        GuardianProfileResponse.SubjectView subject = response.subjects().getFirst();
        assertThat(subject.subject()).isEqualTo(SUBJECT);
        assertThat(subject.average()).isEqualByComparingTo("2.4");
        assertThat(subject.averageStatus()).isEqualTo(AverageStatus.DEFINITIVE);
        assertThat(subject.grades()).hasSize(2);
        GuardianProfileResponse.GradeView assessment = subject.grades().get(0);
        assertThat(assessment.origin()).isEqualTo(GradeOrigin.EVALUACION);
        assertThat(assessment.submissionStatus()).isNull();
        GuardianProfileResponse.GradeView activity = subject.grades().get(1);
        assertThat(activity.origin()).isEqualTo(GradeOrigin.ACTIVIDAD);
        assertThat(activity.submissionStatus()).isEqualTo(SubmissionStatus.PENDIENTE);
    }

    @Test
    void activityStateIsDerivedFromTheDelivery() {
        givenStudent();
        givenEnrollment();
        givenItems();
        when(readRepository.attendanceTotals(STUDENT_ID, GROUP_ID)).thenReturn(new AttendanceTotals(0, 0));
        when(readRepository.publishedActivities(STUDENT_ID, GROUP_ID)).thenReturn(List.of(
                new ActivityItem("Matematicas", "Tarea 1", LocalDate.of(2026, 5, 22), null, null),
                new ActivityItem("Matematicas", "Tarea 2", LocalDate.of(2026, 6, 10), 5L, null),
                new ActivityItem("Matematicas", "Tarea 3", LocalDate.of(2026, 7, 1), 6L, new BigDecimal("4.5"))));

        GuardianProfileResponse response = service.buildProfile(STUDENT_ID, EXPIRES_AT);

        assertThat(response.activities()).extracting(GuardianProfileResponse.ActivityView::status)
                .containsExactly("PENDIENTE", "ENTREGADA", "CALIFICADA");
        assertThat(response.activities().get(0).subject()).isEqualTo("Matematicas");
        assertThat(response.activities().get(0).dueDate()).isEqualTo(LocalDate.of(2026, 5, 22));
    }

    private void givenStudent() {
        Student student = new Student(DocumentType.CEDULA_CIUDADANIA, "1000000001", "Ana", "Restrepo", null,
                StudentStatus.ACTIVO);
        when(studentRepository.findById(STUDENT_ID)).thenReturn(Optional.of(student));
    }

    private void givenEnrollment() {
        when(readRepository.findActiveEnrollment(STUDENT_ID))
                .thenReturn(Optional.of(new ActiveEnrollment(11L, 2, "8", "A", 2026, GROUP_ID)));
    }

    private void givenItems(GradeItemRow... items) {
        when(readRepository.gradeItemRowsOf(STUDENT_ID, GROUP_ID)).thenReturn(List.of(items));
    }

    private static GradeItemRow assessment(Long itemId, String label, int weight, String grade) {
        return new GradeItemRow(SUBJECT_ID, SUBJECT, itemId, label, GradeOrigin.EVALUACION.name(), weight,
                grade == null ? null : new BigDecimal(grade), null, null, 2, null);
    }

    private static GradeItemRow activity(Long itemId, String label, int weight, Long submissionId,
            String grade, LocalDate dueDate) {
        return new GradeItemRow(SUBJECT_ID, SUBJECT, itemId, label, GradeOrigin.ACTIVIDAD.name(), weight,
                grade == null ? null : new BigDecimal(grade), submissionId, dueDate, null, "TAREA");
    }

}
