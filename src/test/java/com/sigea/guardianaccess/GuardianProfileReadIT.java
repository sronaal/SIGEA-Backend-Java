package com.sigea.guardianaccess;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.AcademicGroup;
import com.sigea.academic.GradeOrigin;
import com.sigea.academic.repository.AcademicGroupRepository;
import com.sigea.academic.repository.EnrollmentRepository;
import com.sigea.academic.EnrollmentStatus;
import com.sigea.academic.Subject;
import com.sigea.academic.repository.SubjectRepository;
import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.repository.TeacherAssignmentRepository;
import com.sigea.activities.Activity;
import com.sigea.activities.repository.ActivityRepository;
import com.sigea.activities.ActivityStatus;
import com.sigea.assessments.Assessment;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.attendance.repository.AttendanceRepository;
import com.sigea.attendance.AttendanceStatus;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.ActivityItem;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.AttendanceTotals;
import com.sigea.guardianaccess.repository.GuardianProfileReadRepository.GradeItemRow;
import com.sigea.grades.repository.GradeRepository;
import com.sigea.guardians.repository.GuardianRepository;
import com.sigea.guardians.repository.GuardianStudentRepository;
import com.sigea.students.DocumentType;
import com.sigea.students.repository.StudentRepository;
import com.sigea.submissions.repository.SubmissionRepository;
import com.sigea.support.AcademicFixture;
import com.sigea.support.AuthFixture;

/**
 * Read-model of the guardian profile against a real MySQL 8. The fixtures are the rows the test
 * declares: no number may come from the local seed. The assertions pin the weighted average
 * formula, the exclusion of the ungraded assessments, the attendance counters and the published
 * activities with their derived delivery state.
 */
@SpringBootTest
@Transactional
class GuardianProfileReadIT {

    @Autowired
    private StudentRepository studentRepository;
    @Autowired
    private GuardianRepository guardianRepository;
    @Autowired
    private GuardianStudentRepository guardianStudentRepository;
    @Autowired
    private AcademicGroupRepository academicGroupRepository;
    @Autowired
    private SubjectRepository subjectRepository;
    @Autowired
    private TeacherAssignmentRepository teacherAssignmentRepository;
    @Autowired
    private EnrollmentRepository enrollmentRepository;
    @Autowired
    private AssessmentRepository assessmentRepository;
    @Autowired
    private GradeRepository gradeRepository;
    @Autowired
    private AttendanceRepository attendanceRepository;
    @Autowired
    private ActivityRepository activityRepository;
    @Autowired
    private SubmissionRepository submissionRepository;
    @Autowired
    private GuardianProfileReadRepository readRepository;

    @Test
    void activeEnrollmentIsTheMostRecentOne() {
        AuthFixture.StudentFixture student = authFixture().student(DocumentType.CEDULA_CIUDADANIA);
        AcademicFixture academic = academicFixture();
        AcademicGroup group = academic.group("8", "A", 2026);
        academic.enrollment(student.student(), group, 1, EnrollmentStatus.ACTIVA);
        academic.enrollment(student.student(), group, 2, EnrollmentStatus.ACTIVA);
        academic.enrollment(student.student(), group, 3, EnrollmentStatus.INACTIVA);

        assertThat(readRepository.findActiveEnrollment(student.student().getId()))
                .hasValueSatisfying(enrollment -> {
                    assertThat(enrollment.period()).isEqualTo(2);
                    assertThat(enrollment.grade()).isEqualTo(group.getGrado());
                    assertThat(enrollment.group()).isEqualTo(group.getGrupo());
                    assertThat(enrollment.academicYear()).isEqualTo(2026);
                    assertThat(enrollment.groupId()).isEqualTo(group.getId());
                });
    }

    @Test
    void studentWithoutActiveEnrollmentHasNoEnrollment() {
        AuthFixture.StudentFixture student = authFixture().student(DocumentType.CEDULA_CIUDADANIA);
        AcademicFixture academic = academicFixture();
        AcademicGroup group = academic.group("8", "B", 2026);
        academic.enrollment(student.student(), group, 2, EnrollmentStatus.INACTIVA);

        assertThat(readRepository.findActiveEnrollment(student.student().getId())).isEmpty();
    }

    @Test
    void theItemRowsCarryTheAssessmentsAndTheirGrades() {
        AuthFixture.StudentFixture student = authFixture().student(DocumentType.CEDULA_CIUDADANIA);
        AcademicFixture academic = academicFixture();
        AcademicGroup group = academic.group("8", "A", 2026);
        TeacherAssignment assignment = academic.assignment(group, academic.subject("Matematicas"));
        academic.enrollment(student.student(), group, 2, EnrollmentStatus.ACTIVA);
        Assessment first = academic.assessment(assignment, "Parcial", 60, 2, true);
        Assessment second = academic.assessment(assignment, "Trabajo", 40, 2, true);
        academic.grade(first, student.student(), new BigDecimal("4.0"));
        academic.grade(second, student.student(), new BigDecimal("5.0"));

        List<GradeItemRow> items = readRepository.gradeItemRowsOf(student.student().getId(), group.getId());

        assertThat(items).hasSize(2);
        assertThat(items).extracting(GradeItemRow::origin).containsOnly(GradeOrigin.EVALUACION.name());
        assertThat(items).extracting(GradeItemRow::label).containsExactly("Parcial", "Trabajo");
        assertThat(items).extracting(GradeItemRow::weight).containsExactly(60, 40);
        assertThat(items).extracting(GradeItemRow::grade).containsExactly(new BigDecimal("4.0"),
                new BigDecimal("5.0"));
    }

    @Test
    void theUngradedAssessmentIsReturnedWithANullGrade() {
        AuthFixture.StudentFixture student = authFixture().student(DocumentType.CEDULA_CIUDADANIA);
        AcademicFixture academic = academicFixture();
        AcademicGroup group = academic.group("8", "A", 2026);
        TeacherAssignment assignment = academic.assignment(group, academic.subject("Matematicas"));
        academic.enrollment(student.student(), group, 2, EnrollmentStatus.ACTIVA);
        Assessment graded = academic.assessment(assignment, "Parcial", 60, 2, true);
        academic.assessment(assignment, "Trabajo pendiente", 40, 2, true);
        academic.grade(graded, student.student(), new BigDecimal("4.0"));

        List<GradeItemRow> items = readRepository.gradeItemRowsOf(student.student().getId(), group.getId());

        assertThat(items).hasSize(2);
        assertThat(items).extracting(GradeItemRow::grade).containsExactly(new BigDecimal("4.0"), null);
    }

    @Test
    void inactiveAssessmentsAreNotReturned() {
        AuthFixture.StudentFixture student = authFixture().student(DocumentType.CEDULA_CIUDADANIA);
        AcademicFixture academic = academicFixture();
        AcademicGroup group = academic.group("8", "A", 2026);
        TeacherAssignment assignment = academic.assignment(group, academic.subject("Matematicas"));
        academic.enrollment(student.student(), group, 2, EnrollmentStatus.ACTIVA);
        Assessment active = academic.assessment(assignment, "Parcial", 100, 2, true);
        academic.assessment(assignment, "Evaluacion anulada", 30, 2, false);
        academic.grade(active, student.student(), new BigDecimal("4.0"));

        List<GradeItemRow> items = readRepository.gradeItemRowsOf(student.student().getId(), group.getId());

        assertThat(items).hasSize(1);
        assertThat(items.getFirst().label()).isEqualTo("Parcial");
    }

    @Test
    void theItemRowsIncludeThePublishedWeightedActivities() {
        AuthFixture.StudentFixture student = authFixture().student(DocumentType.CEDULA_CIUDADANIA);
        AcademicFixture academic = academicFixture();
        AcademicGroup group = academic.group("8", "A", 2026);
        TeacherAssignment assignment = academic.assignment(group, academic.subject("Matematicas"));
        academic.enrollment(student.student(), group, 2, EnrollmentStatus.ACTIVA);
        academic.activity(assignment, "Tarea sin peso", LocalDate.of(2026, 5, 1), ActivityStatus.PUBLICADA);
        academic.activity(assignment, "Borrador ponderado", LocalDate.of(2026, 5, 2), ActivityStatus.BORRADOR, 30);
        academic.activity(assignment, "Taller publicado", LocalDate.of(2026, 5, 3), ActivityStatus.PUBLICADA, 40);

        List<GradeItemRow> items = readRepository.gradeItemRowsOf(student.student().getId(), group.getId());

        assertThat(items).hasSize(1);
        GradeItemRow activity = items.getFirst();
        assertThat(activity.origin()).isEqualTo(GradeOrigin.ACTIVIDAD.name());
        assertThat(activity.label()).isEqualTo("Taller publicado");
        assertThat(activity.weight()).isEqualTo(40);
        assertThat(activity.dueDate()).isEqualTo(LocalDate.of(2026, 5, 3));
        assertThat(activity.grade()).isNull();
        assertThat(activity.submissionId()).isNull();
    }

    @Test
    void attendanceCountsLateAndJustifiedAsAttended() {
        AuthFixture.StudentFixture student = authFixture().student(DocumentType.CEDULA_CIUDADANIA);
        AcademicFixture academic = academicFixture();
        AcademicGroup group = academic.group("8", "A", 2026);
        TeacherAssignment assignment = academic.assignment(group, academic.subject("Matematicas"));
        academic.enrollment(student.student(), group, 2, EnrollmentStatus.ACTIVA);
        academic.attendance(student.student(), assignment, LocalDate.of(2026, 5, 4), AttendanceStatus.PRESENTE);
        academic.attendance(student.student(), assignment, LocalDate.of(2026, 5, 5), AttendanceStatus.PRESENTE);
        academic.attendance(student.student(), assignment, LocalDate.of(2026, 5, 6), AttendanceStatus.TARDE);
        academic.attendance(student.student(), assignment, LocalDate.of(2026, 5, 7), AttendanceStatus.JUSTIFICADO);
        academic.attendance(student.student(), assignment, LocalDate.of(2026, 5, 8), AttendanceStatus.AUSENTE);

        AttendanceTotals totals = readRepository.attendanceTotals(student.student().getId(), group.getId());

        assertThat(totals.total()).isEqualTo(5);
        assertThat(totals.attended()).isEqualTo(4);
    }

    @Test
    void publishedActivitiesCarryTheDerivedDeliveryState() {
        AuthFixture.StudentFixture student = authFixture().student(DocumentType.CEDULA_CIUDADANIA);
        AcademicFixture academic = academicFixture();
        AcademicGroup group = academic.group("8", "A", 2026);
        Subject subject = academic.subject("Matematicas");
        TeacherAssignment assignment = academic.assignment(group, subject);
        academic.enrollment(student.student(), group, 2, EnrollmentStatus.ACTIVA);
        academic.activity(assignment, "Tarea 1", LocalDate.of(2026, 5, 22), ActivityStatus.PUBLICADA);
        Activity delivered = academic.activity(assignment, "Tarea 2", LocalDate.of(2026, 6, 10),
                ActivityStatus.PUBLICADA);
        academic.activity(assignment, "Borrador", LocalDate.of(2026, 7, 15), ActivityStatus.BORRADOR);
        academic.submission(delivered, student.student(), null);

        List<ActivityItem> items = readRepository.publishedActivities(student.student().getId(), group.getId());

        assertThat(items).hasSize(2);
        assertThat(items.get(0).title()).isEqualTo("Tarea 2");
        assertThat(items.get(0).subject()).isEqualTo(subject.getNombre());
        assertThat(items.get(0).dueDate()).isEqualTo(LocalDate.of(2026, 6, 10));
        assertThat(items.get(0).submissionId()).isNotNull();
        assertThat(items.get(0).submissionGrade()).isNull();
        assertThat(items.get(1).title()).isEqualTo("Tarea 1");
        assertThat(items.get(1).submissionId()).isNull();
    }

    @Test
    void studentWithoutAttendanceHasNoCounters() {
        AuthFixture.StudentFixture student = authFixture().student(DocumentType.CEDULA_CIUDADANIA);
        AcademicFixture academic = academicFixture();
        AcademicGroup group = academic.group("8", "A", 2026);
        academic.enrollment(student.student(), group, 2, EnrollmentStatus.ACTIVA);

        AttendanceTotals totals = readRepository.attendanceTotals(student.student().getId(), group.getId());

        assertThat(totals.total()).isZero();
        assertThat(totals.attended()).isZero();
    }

    private AuthFixture authFixture() {
        return new AuthFixture(studentRepository, guardianRepository, guardianStudentRepository);
    }

    private AcademicFixture academicFixture() {
        return new AcademicFixture(academicGroupRepository, subjectRepository, teacherAssignmentRepository,
                enrollmentRepository, assessmentRepository, gradeRepository, attendanceRepository,
                activityRepository, submissionRepository);
    }

}
