package com.sigea.studentportal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.web.servlet.MockMvc;

import com.sigea.academic.AcademicGroup;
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
import com.sigea.auth.service.JwtTokenService;
import com.sigea.grades.repository.GradeRepository;
import com.sigea.students.DocumentType;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;
import com.sigea.students.StudentStatus;
import com.sigea.submissions.Submission;
import com.sigea.submissions.repository.SubmissionRepository;
import com.sigea.support.AcademicFixture;
import com.sigea.support.UserFixture;
import com.sigea.support.UserFixture.AccountFixture;
import com.sigea.users.repository.UserAccountRepository;

/**
 * Wave 5: the student portal. The student sees its own academic read-model, always resolved from
 * the {@code sid} claim of the token, and delivers a published activity of its own group exactly
 * once. Every figure comes from the real rows of the fixtures: a metric without data is reported
 * as {@code null} plus {@code UNAVAILABLE}, never as an invented number.
 */
@SpringBootTest
@AutoConfigureMockMvc
class StudentPortalIT {

    private static final LocalDate GRADED_DUE_DATE = LocalDate.of(2026, 5, 18);
    private static final LocalDate SUBMITTED_DUE_DATE = LocalDate.of(2026, 5, 20);
    private static final LocalDate PENDING_DUE_DATE = LocalDate.of(2026, 5, 22);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private StudentRepository studentRepository;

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

    private AcademicFixture academic;
    private UserFixture users;

    private AccountFixture juanAccount;
    private AccountFixture professor;
    private Student juan;
    private AcademicGroup group;
    private Subject subject;
    private TeacherAssignment ownAssignment;
    private Assessment gradedAssessment;
    private Assessment pendingAssessment;
    private Activity gradedActivity;
    private Activity submittedActivity;
    private Activity pendingActivity;
    private Activity draftActivity;
    private Activity foreignActivity;

    @BeforeEach
    void setUp() {
        academic = new AcademicFixture(academicGroupRepository, subjectRepository, teacherAssignmentRepository,
                enrollmentRepository, assessmentRepository, gradeRepository, attendanceRepository,
                activityRepository, submissionRepository);
        users = new UserFixture(userAccountRepository, passwordEncoder);
        givenWorld();
    }

    // -------------------------------------------------------------------- profile

    @Test
    void theStudentProfileComesFromTheTokenAndCarriesTheActiveEnrollment() throws Exception {
        Long anotherStudentId = student("Pedro", "Paz", null).getId();

        mockMvc.perform(get("/api/v1/students/me")
                        .param("studentId", String.valueOf(anotherStudentId))
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(juan.getId()))
                .andExpect(jsonPath("$.nombres").value("Juan"))
                .andExpect(jsonPath("$.apellidos").value("Perez"))
                .andExpect(jsonPath("$.tipoDocumento").value("TARJETA_IDENTIDAD"))
                .andExpect(jsonPath("$.numeroDocumento").value(juan.getNumeroDocumento()))
                .andExpect(jsonPath("$.correoInstitucional").value("juan.perez@example.com"))
                .andExpect(jsonPath("$.enrollment.academicYear").value(2026))
                .andExpect(jsonPath("$.enrollment.grade").value(group.getGrado()))
                .andExpect(jsonPath("$.enrollment.group").value(group.getGrupo()))
                .andExpect(jsonPath("$.enrollment.period").value(1));
    }

    @Test
    void theProfileWithoutActiveEnrollmentHasNullEnrollmentFields() throws Exception {
        Student sofia = student("Sofia", "Vargas", null);
        AccountFixture sofiaAccount = users.student(sofia);

        mockMvc.perform(get("/api/v1/students/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sofiaAccount, sofia)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(sofia.getId()))
                .andExpect(jsonPath("$.enrollment.academicYear").doesNotExist())
                .andExpect(jsonPath("$.enrollment.grade").doesNotExist())
                .andExpect(jsonPath("$.enrollment.group").doesNotExist())
                .andExpect(jsonPath("$.enrollment.period").doesNotExist());
    }

    // ------------------------------------------------------------------ dashboard

    @Test
    void theDashboardReportsTheRealWeightedAverageAndAttendance() throws Exception {
        mockMvc.perform(get("/api/v1/students/me/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics.generalAverage").value(4.0))
                .andExpect(jsonPath("$.metrics.averageStatus").value("PROVISIONAL"))
                .andExpect(jsonPath("$.metrics.attendancePercentage").value(75))
                .andExpect(jsonPath("$.metrics.attendanceStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.metrics.pendingActivities").value(1))
                .andExpect(jsonPath("$.metrics.submittedActivities").value(1))
                .andExpect(jsonPath("$.metrics.gradedActivities").value(1))
                .andExpect(jsonPath("$.nextActivities.length()").value(1))
                .andExpect(jsonPath("$.nextActivities[0].id").value(pendingActivity.getId()))
                .andExpect(jsonPath("$.nextActivities[0].title").value("Taller pendiente"))
                .andExpect(jsonPath("$.nextActivities[0].subject").value(subject.getNombre()))
                .andExpect(jsonPath("$.nextActivities[0].dueDate").value("2026-05-22"))
                .andExpect(jsonPath("$.nextActivities[0].status").value("PENDIENTE"))
                .andExpect(jsonPath("$.recentGrades.length()").value(1))
                .andExpect(jsonPath("$.recentGrades[0].assessment").value("Parcial 1"))
                .andExpect(jsonPath("$.recentGrades[0].subject").value(subject.getNombre()))
                .andExpect(jsonPath("$.recentGrades[0].weight").value(60))
                .andExpect(jsonPath("$.recentGrades[0].grade").value(4.0));
    }

    @Test
    void theDashboardIsUnavailableWithoutData() throws Exception {
        Student sofia = student("Sofia", "Vargas", null);
        AccountFixture sofiaAccount = users.student(sofia);

        mockMvc.perform(get("/api/v1/students/me/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sofiaAccount, sofia)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics.generalAverage").doesNotExist())
                .andExpect(jsonPath("$.metrics.averageStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.metrics.attendancePercentage").doesNotExist())
                .andExpect(jsonPath("$.metrics.attendanceStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.metrics.pendingActivities").value(0))
                .andExpect(jsonPath("$.metrics.submittedActivities").value(0))
                .andExpect(jsonPath("$.metrics.gradedActivities").value(0))
                .andExpect(jsonPath("$.nextActivities.length()").value(0))
                .andExpect(jsonPath("$.recentGrades.length()").value(0));
    }

    @Test
    void aCompleteWeightedAverageIsDefinitive() throws Exception {
        academic.grade(pendingAssessment, juan, new BigDecimal("5.0"));

        mockMvc.perform(get("/api/v1/students/me/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics.generalAverage").value(4.4))
                .andExpect(jsonPath("$.metrics.averageStatus").value("DEFINITIVE"));
    }

    // --------------------------------------------------------------------- grades

    @Test
    void theGradesBreakDownBySubjectAndExcludeTheUngradedAssessmentFromTheAverage() throws Exception {
        mockMvc.perform(get("/api/v1/students/me/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generalAverage").value(4.0))
                .andExpect(jsonPath("$.averageStatus").value("PROVISIONAL"))
                .andExpect(jsonPath("$.subjects.length()").value(1))
                .andExpect(jsonPath("$.subjects[0].subject").value(subject.getNombre()))
                .andExpect(jsonPath("$.subjects[0].average").value(4.0))
                .andExpect(jsonPath("$.subjects[0].averageStatus").value("PROVISIONAL"))
                .andExpect(jsonPath("$.subjects[0].grades.length()").value(2))
                .andExpect(jsonPath("$.subjects[0].grades[0].assessmentId").value(gradedAssessment.getId()))
                .andExpect(jsonPath("$.subjects[0].grades[0].assessment").value("Parcial 1"))
                .andExpect(jsonPath("$.subjects[0].grades[0].weight").value(60))
                .andExpect(jsonPath("$.subjects[0].grades[0].grade").value(4.0))
                .andExpect(jsonPath("$.subjects[0].grades[0].period").value(2))
                .andExpect(jsonPath("$.subjects[0].grades[1].assessment").value("Trabajo pendiente"))
                .andExpect(jsonPath("$.subjects[0].grades[1].weight").value(40))
                .andExpect(jsonPath("$.subjects[0].grades[1].grade").doesNotExist());
    }

    @Test
    void theGradesOfAStudentWithWeightedActivitiesShowTheUnifiedAverageAndTheBreakdown() throws Exception {
        Student ana = student("Ana", "Gomez", "ana.gomez@example.com");
        AccountFixture anaAccount = users.student(ana);
        AcademicGroup otherGroup = academic.group("10", "A", 2026);
        Subject otherSubject = academic.subject("Fisica");
        TeacherAssignment otherAssignment = academic.assignment(professor.user().getId(), otherGroup,
                otherSubject);
        academic.enrollment(ana, otherGroup, 1, EnrollmentStatus.ACTIVA);

        Assessment assessment = academic.assessment(otherAssignment, "Parcial", 60, 1, true);
        academic.grade(assessment, ana, new BigDecimal("4.0"));
        // Overdue and never delivered: the shared rule counts it as a resolved zero.
        academic.activity(otherAssignment, "Taller vencido", LocalDate.of(2026, 5, 1),
                ActivityStatus.PUBLICADA, 40);

        mockMvc.perform(get("/api/v1/students/me/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(anaAccount, ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generalAverage").value(2.4))
                .andExpect(jsonPath("$.averageStatus").value("DEFINITIVE"))
                .andExpect(jsonPath("$.subjects.length()").value(1))
                .andExpect(jsonPath("$.subjects[0].subject").value(otherSubject.getNombre()))
                .andExpect(jsonPath("$.subjects[0].average").value(2.4))
                .andExpect(jsonPath("$.subjects[0].averageStatus").value("DEFINITIVE"))
                .andExpect(jsonPath("$.subjects[0].grades.length()").value(1))
                .andExpect(jsonPath("$.subjects[0].activities.length()").value(1))
                .andExpect(jsonPath("$.subjects[0].activities[0].activity").value("Taller vencido"))
                .andExpect(jsonPath("$.subjects[0].activities[0].type").value("TAREA"))
                .andExpect(jsonPath("$.subjects[0].activities[0].weight").value(40))
                .andExpect(jsonPath("$.subjects[0].activities[0].grade").doesNotExist())
                .andExpect(jsonPath("$.subjects[0].activities[0].submissionStatus").value("PENDIENTE"))
                .andExpect(jsonPath("$.subjects[0].breakdown.byOrigin.length()").value(2))
                .andExpect(jsonPath("$.subjects[0].breakdown.byOrigin[0].origin").value("EVALUACION"))
                .andExpect(jsonPath("$.subjects[0].breakdown.byOrigin[0].average").value(4.0))
                .andExpect(jsonPath("$.subjects[0].breakdown.byOrigin[0].weight").value(60))
                .andExpect(jsonPath("$.subjects[0].breakdown.byOrigin[1].origin").value("ACTIVIDAD"))
                .andExpect(jsonPath("$.subjects[0].breakdown.byOrigin[1].average").value(0.0))
                .andExpect(jsonPath("$.subjects[0].breakdown.byOrigin[1].weight").value(40))
                .andExpect(jsonPath("$.subjects[0].breakdown.byType.length()").value(1))
                .andExpect(jsonPath("$.subjects[0].breakdown.byType[0].type").value("TAREA"));

        // The dashboard reads the same rule: one number, never two.
        mockMvc.perform(get("/api/v1/students/me/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, bearer(anaAccount, ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics.generalAverage").value(2.4))
                .andExpect(jsonPath("$.metrics.averageStatus").value("DEFINITIVE"));
    }

    @Test
    void theGradesOfAStudentWithoutDataAreUnavailable() throws Exception {
        Student sofia = student("Sofia", "Vargas", null);
        AccountFixture sofiaAccount = users.student(sofia);

        mockMvc.perform(get("/api/v1/students/me/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sofiaAccount, sofia)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generalAverage").doesNotExist())
                .andExpect(jsonPath("$.averageStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.subjects.length()").value(0));
    }

    // ----------------------------------------------------------------- activities

    @Test
    void theStudentSeesOnlyPublishedActivitiesOfItsOwnGroupsWithTheDerivedState() throws Exception {
        mockMvc.perform(get("/api/v1/students/me/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activities.length()").value(3))
                .andExpect(jsonPath("$.activities[0].id").value(gradedActivity.getId()))
                .andExpect(jsonPath("$.activities[0].title").value("Taller calificado"))
                .andExpect(jsonPath("$.activities[0].subject").value(subject.getNombre()))
                .andExpect(jsonPath("$.activities[0].dueDate").value("2026-05-18"))
                .andExpect(jsonPath("$.activities[0].description").value("Descripcion de la actividad"))
                .andExpect(jsonPath("$.activities[0].status").value("CALIFICADA"))
                .andExpect(jsonPath("$.activities[0].grade").value(4.5))
                .andExpect(jsonPath("$.activities[0].feedback").value("Buen desarrollo del argumento."))
                // The delivery id lets the screen reach the attachments without a second round trip.
                .andExpect(jsonPath("$.activities[0].submissionId")
                        .value(submissionOf(gradedActivity).getId()))
                .andExpect(jsonPath("$.activities[1].id").value(submittedActivity.getId()))
                .andExpect(jsonPath("$.activities[1].status").value("ENTREGADA"))
                .andExpect(jsonPath("$.activities[1].grade").doesNotExist())
                .andExpect(jsonPath("$.activities[1].submissionId")
                        .value(submissionOf(submittedActivity).getId()))
                .andExpect(jsonPath("$.activities[2].id").value(pendingActivity.getId()))
                .andExpect(jsonPath("$.activities[2].status").value("PENDIENTE"))
                .andExpect(jsonPath("$.activities[2].submissionId").value(nullValue()));
    }

    // ---------------------------------------------------------------- submissions

    @Test
    void theStudentSeesItsOwnSubmissions() throws Exception {
        mockMvc.perform(get("/api/v1/students/me/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.submissions.length()").value(2))
                .andExpect(jsonPath("$.submissions[0].activityId").value(gradedActivity.getId()))
                .andExpect(jsonPath("$.submissions[0].title").value("Taller calificado"))
                .andExpect(jsonPath("$.submissions[0].subject").value(subject.getNombre()))
                .andExpect(jsonPath("$.submissions[0].submittedAt").value("2026-05-21T11:00:00"))
                .andExpect(jsonPath("$.submissions[0].status").value("CALIFICADA"))
                .andExpect(jsonPath("$.submissions[0].grade").value(4.5))
                .andExpect(jsonPath("$.submissions[0].feedback").value("Buen desarrollo del argumento."))
                .andExpect(jsonPath("$.submissions[1].activityId").value(submittedActivity.getId()))
                .andExpect(jsonPath("$.submissions[1].status").value("ENTREGADA"))
                .andExpect(jsonPath("$.submissions[1].grade").doesNotExist());
    }

    // ----------------------------------------------------------------- attendance

    @Test
    void theStudentSeesItsOwnAttendanceAndThePercentage() throws Exception {
        mockMvc.perform(get("/api/v1/students/me/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.percentage").value(75))
                .andExpect(jsonPath("$.records.length()").value(4))
                .andExpect(jsonPath("$.records[0].assignmentId").value(ownAssignment.getId()))
                .andExpect(jsonPath("$.records[0].subject").value(subject.getNombre()))
                .andExpect(jsonPath("$.records[0].date").value("2026-05-08"))
                .andExpect(jsonPath("$.records[0].status").value("AUSENTE"))
                .andExpect(jsonPath("$.records[1].date").value("2026-05-07"))
                .andExpect(jsonPath("$.records[1].status").value("JUSTIFICADO"))
                .andExpect(jsonPath("$.records[2].date").value("2026-05-06"))
                .andExpect(jsonPath("$.records[2].status").value("TARDE"))
                .andExpect(jsonPath("$.records[3].date").value("2026-05-04"))
                .andExpect(jsonPath("$.records[3].status").value("PRESENTE"));
    }

    // ------------------------------------------------------------------- delivery

    @Test
    void theStudentDeliversAPublishedActivityOfItsGroup() throws Exception {
        mockMvc.perform(post("/api/v1/activities/" + pendingActivity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Adjunto mi informe final.\",\"archivoRef\":\"informe.pdf\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.activityId").value(pendingActivity.getId()))
                .andExpect(jsonPath("$.title").value("Taller pendiente"))
                .andExpect(jsonPath("$.status").value("ENTREGADA"))
                .andExpect(jsonPath("$.grade").doesNotExist());

        Submission persisted = submissionRepository.findAll().stream()
                .filter(submission -> submission.getActivity().getId().equals(pendingActivity.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(persisted.getStudent().getId()).isEqualTo(juan.getId());
        assertThat(persisted.getContenido()).isEqualTo("Adjunto mi informe final.");
        assertThat(persisted.getArchivoRef()).isEqualTo("informe.pdf");
        assertThat(persisted.getFechaEntrega()).isNotNull();
        assertThat(persisted.getNota()).isNull();
    }

    @Test
    void aSecondDeliveryOfTheSameActivityIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/activities/" + pendingActivity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Primera entrega\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/activities/" + pendingActivity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Segunda entrega\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("SUBMISSION_ALREADY_EXISTS"));

        long deliveries = submissionRepository.findAll().stream()
                .filter(submission -> submission.getActivity().getId().equals(pendingActivity.getId()))
                .count();
        assertThat(deliveries).isEqualTo(1);
    }

    @Test
    void aDraftOrForeignActivityIsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/activities/" + draftActivity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Intento en borrador\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/activities/" + foreignActivity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Intento en otro grupo\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void aDeliveryWithoutContentOrFileReferenceIsRejected() throws Exception {
        expectBadRequest("{}");
        expectBadRequest("{\"contenido\":\"   \",\"archivoRef\":\"\"}");

        long deliveries = submissionRepository.findAll().stream()
                .filter(submission -> submission.getActivity().getId().equals(pendingActivity.getId()))
                .count();
        assertThat(deliveries).isZero();
    }

    // -------------------------------------------------------------- resubmission

    @Test
    void theStudentResubmitsAnUngradedDeliveryBeforeTheDueDate() throws Exception {
        Activity futureActivity = academic.activity(ownAssignment, "Taller futuro",
                LocalDate.now().plusDays(3), ActivityStatus.PUBLICADA);
        Submission delivery = submissionRepository.save(new Submission(futureActivity, juan,
                "Primera version", null, LocalDateTime.now(), null, null));

        Submission before = submissionRepository.findById(delivery.getId()).orElseThrow();
        LocalDateTime deliveryMoment = before.getFechaEntrega();

        mockMvc.perform(patch("/api/v1/students/me/deliveries/" + delivery.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Version corregida\",\"archivoRef\":\"informe-v2.pdf\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(delivery.getId()))
                .andExpect(jsonPath("$.activityId").value(futureActivity.getId()))
                .andExpect(jsonPath("$.status").value("ENTREGADA"))
                .andExpect(jsonPath("$.grade").doesNotExist());

        Submission persisted = submissionRepository.findById(delivery.getId()).orElseThrow();
        assertThat(persisted.getContenido()).isEqualTo("Version corregida");
        assertThat(persisted.getArchivoRef()).isEqualTo("informe-v2.pdf");
        assertThat(persisted.getActualizadoEn()).isNotNull();
        assertThat(persisted.getFechaEntrega()).isEqualTo(deliveryMoment);
    }

    @Test
    void theStudentMaySendOnlyThePartThatChanged() throws Exception {
        Activity futureActivity = academic.activity(ownAssignment, "Taller parcial",
                LocalDate.now().plusDays(3), ActivityStatus.PUBLICADA);
        Submission delivery = submissionRepository.save(new Submission(futureActivity, juan,
                "Contenido original", "original.pdf", LocalDateTime.now(), null, null));

        mockMvc.perform(patch("/api/v1/students/me/deliveries/" + delivery.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Contenido corregido\"}"))
                .andExpect(status().isOk());

        Submission persisted = submissionRepository.findById(delivery.getId()).orElseThrow();
        assertThat(persisted.getContenido()).isEqualTo("Contenido corregido");
        assertThat(persisted.getArchivoRef()).isEqualTo("original.pdf");
    }

    @Test
    void aGradedDeliveryIsFrozen() throws Exception {
        Submission graded = submissionOf(gradedActivity);

        mockMvc.perform(patch("/api/v1/students/me/deliveries/" + graded.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Intento de cambio\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("SUBMISSION_ALREADY_GRADED"));

        Submission persisted = submissionRepository.findById(graded.getId()).orElseThrow();
        assertThat(persisted.getContenido()).isEqualTo("Contenido calificado");
    }

    @Test
    void aDeliveryOfAPassedDueDateIsFrozen() throws Exception {
        // submittedActivity was due on 2026-05-20, in the past for every run of this suite.
        Submission late = submissionOf(submittedActivity);

        mockMvc.perform(patch("/api/v1/students/me/deliveries/" + late.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Entrega tardia\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("SUBMISSION_DEADLINE_PASSED"));
    }

    @Test
    void aDeliveryOfAnotherStudentIsNotFound() throws Exception {
        Student pedro = student("Pedro", "Paz", null);
        Submission foreign = submissionRepository.save(new Submission(pendingActivity, pedro,
                "Entrega de Pedro", null, LocalDateTime.now(), null, null));

        mockMvc.perform(patch("/api/v1/students/me/deliveries/" + foreign.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Intento ajeno\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(patch("/api/v1/students/me/deliveries/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Intento fantasma\"}"))
                .andExpect(status().isNotFound());

        assertThat(submissionRepository.findById(foreign.getId()).orElseThrow().getContenido())
                .isEqualTo("Entrega de Pedro");
    }

    @Test
    void anEmptyResubmissionIsRejected() throws Exception {
        Activity futureActivity = academic.activity(ownAssignment, "Taller vacio",
                LocalDate.now().plusDays(3), ActivityStatus.PUBLICADA);
        Submission delivery = submissionRepository.save(new Submission(futureActivity, juan,
                "Contenido original", null, LocalDateTime.now(), null, null));

        mockMvc.perform(patch("/api/v1/students/me/deliveries/" + delivery.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        assertThat(submissionRepository.findById(delivery.getId()).orElseThrow().getContenido())
                .isEqualTo("Contenido original");
    }

    // ------------------------------------------------------------------ security

    @Test
    void aTeacherTokenIsForbiddenOnTheStudentRoutes() throws Exception {
        mockMvc.perform(get("/api/v1/students/me/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));

        mockMvc.perform(post("/api/v1/activities/" + pendingActivity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor, null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Entrega del profesor\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void aStudentTokenWithoutTheStudentClaimIsForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/students/me")
                        .header(HttpHeaders.AUTHORIZATION, token(juanAccount.user().getId(),
                                JwtTokenService.STUDENT_SCOPE, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));

        mockMvc.perform(post("/api/v1/activities/" + pendingActivity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, token(juanAccount.user().getId(),
                                JwtTokenService.STUDENT_SCOPE, null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Entrega sin vinculo\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    // -------------------------------------------------------------------- helpers

    private void givenWorld() {
        professor = users.teacher();
        juan = student("Juan", "Perez", "juan.perez@example.com");
        juanAccount = users.student(juan);
        group = academic.group("8", "A", 2026);
        subject = academic.subject("Matematicas");
        ownAssignment = academic.assignment(professor.user().getId(), group, subject);
        academic.enrollment(juan, group, 1, EnrollmentStatus.ACTIVA);

        gradedAssessment = academic.assessment(ownAssignment, "Parcial 1", 60, 2, true);
        pendingAssessment = academic.assessment(ownAssignment, "Trabajo pendiente", 40, 2, true);
        academic.grade(gradedAssessment, juan, new BigDecimal("4.0"));

        // Rows of another group must never leak into the student read-model.
        AcademicGroup otherGroup = academic.group("9", "B", 2026);
        TeacherAssignment foreignAssignment = academic.assignment(professor.user().getId(), otherGroup,
                academic.subject("Ciencias"));
        Assessment foreignAssessment = academic.assessment(foreignAssignment, "Parcial ajeno", 100, 2, true);
        academic.grade(foreignAssessment, juan, new BigDecimal("5.0"));
        academic.attendance(juan, foreignAssignment, LocalDate.of(2026, 5, 5), AttendanceStatus.PRESENTE);

        gradedActivity = academic.activity(ownAssignment, "Taller calificado", GRADED_DUE_DATE,
                ActivityStatus.PUBLICADA);
        submittedActivity = academic.activity(ownAssignment, "Taller entregado", SUBMITTED_DUE_DATE,
                ActivityStatus.PUBLICADA);
        pendingActivity = academic.activity(ownAssignment, "Taller pendiente", PENDING_DUE_DATE,
                ActivityStatus.PUBLICADA);
        draftActivity = academic.activity(ownAssignment, "Taller en borrador", LocalDate.of(2026, 5, 1),
                ActivityStatus.BORRADOR);
        foreignActivity = academic.activity(foreignAssignment, "Taller de otro grupo", LocalDate.of(2026, 5, 19),
                ActivityStatus.PUBLICADA);

        submissionRepository.save(new Submission(submittedActivity, juan, "Contenido entregado", null,
                LocalDateTime.of(2026, 5, 20, 10, 0), null, null));
        submissionRepository.save(new Submission(gradedActivity, juan, "Contenido calificado", null,
                LocalDateTime.of(2026, 5, 21, 11, 0), new BigDecimal("4.5"), "Buen desarrollo del argumento."));

        academic.attendance(juan, ownAssignment, LocalDate.of(2026, 5, 4), AttendanceStatus.PRESENTE);
        academic.attendance(juan, ownAssignment, LocalDate.of(2026, 5, 6), AttendanceStatus.TARDE);
        academic.attendance(juan, ownAssignment, LocalDate.of(2026, 5, 7), AttendanceStatus.JUSTIFICADO);
        academic.attendance(juan, ownAssignment, LocalDate.of(2026, 5, 8), AttendanceStatus.AUSENTE);
    }

    private Student student(String nombres, String apellidos, String correoInstitucional) {
        String documento = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return studentRepository.save(new Student(DocumentType.TARJETA_IDENTIDAD, documento, nombres, apellidos,
                correoInstitucional, StudentStatus.ACTIVO));
    }

    /** The delivery of Juan for the given activity, as stored by {@link #givenWorld()}. */
    private Submission submissionOf(Activity activity) {
        return submissionRepository.findAll().stream()
                .filter(submission -> submission.getActivity().getId().equals(activity.getId())
                        && submission.getStudent().getId().equals(juan.getId()))
                .findFirst()
                .orElseThrow();
    }

    private void expectBadRequest(String body) throws Exception {        mockMvc.perform(post("/api/v1/activities/" + pendingActivity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    private String bearer(AccountFixture account, Student student) {
        String scope = student == null ? JwtTokenService.TEACHER_SCOPE : JwtTokenService.STUDENT_SCOPE;
        Long estudianteId = student == null ? null : student.getId();
        return token(account.user().getId(), scope, estudianteId);
    }

    private String token(Long usuarioId, String scope, Long estudianteId) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("sigea")
                .subject(String.valueOf(usuarioId))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600))
                .claim("scope", scope);
        if (estudianteId != null) {
            claims.claim(JwtTokenService.STUDENT_ID_CLAIM, estudianteId);
        }
        return "Bearer " + jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

}
