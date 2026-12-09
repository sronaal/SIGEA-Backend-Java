package com.sigea.academic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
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

import com.sigea.academic.repository.AcademicGroupRepository;
import com.sigea.academic.repository.EnrollmentRepository;
import com.sigea.academic.repository.SubjectRepository;
import com.sigea.academic.repository.TeacherAssignmentRepository;
import com.sigea.activities.Activity;
import com.sigea.activities.repository.ActivityRepository;
import com.sigea.activities.ActivityStatus;
import com.sigea.assessments.Assessment;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.auth.service.JwtTokenService;
import com.sigea.grades.Grade;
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

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.sigea.activities.service.ActivityService;
import com.sigea.assessments.service.AssessmentService;
import com.sigea.common.exception.ApiException;
import com.sigea.teacherworkspace.dto.ActivityCreateRequest;
import com.sigea.teacherworkspace.dto.AssessmentCreateRequest;

/**
 * Wave 4: the academic writing of the teacher workspace. The professor creates and publishes the
 * activities of its own assignments, reads and grades the deliveries, creates assessments under
 * the 100 % active-weight limit and records the grades of a group in a batch. Every write or read
 * over a resource of another professor answers 404, never 403.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AcademicWriteIT {

    private static final LocalDate DUE_DATE = LocalDate.of(2026, 5, 30);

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
    private ActivityRepository activityRepository;

    @Autowired
    private SubmissionRepository submissionRepository;

    @Autowired
    private AssessmentService assessmentService;

    @Autowired
    private ActivityService activityService;

    private AcademicFixture academic;
    private UserFixture users;

    private AccountFixture professor;
    private AccountFixture otherProfessor;
    private AcademicGroup group;
    private Subject subject;
    private TeacherAssignment ownAssignment;
    private TeacherAssignment foreignAssignment;
    private Student ana;
    private Student luis;

    @BeforeEach
    void setUp() {
        academic = new AcademicFixture(academicGroupRepository, subjectRepository, teacherAssignmentRepository,
                enrollmentRepository, assessmentRepository, gradeRepository, null, activityRepository,
                submissionRepository);
        users = new UserFixture(userAccountRepository, passwordEncoder);
        givenWorld();
    }

    // ---------------------------------------------------------------- activities

    @Test
    void theProfessorCreatesAnActivityAsDraft() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activity("Taller de ecuaciones", "Resuelve el taller", DUE_DATE, "BORRADOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Taller de ecuaciones"))
                .andExpect(jsonPath("$.description").value("Resuelve el taller"))
                .andExpect(jsonPath("$.dueDate").value("2026-05-30"))
                .andExpect(jsonPath("$.status").value("BORRADOR"));

        assertThat(activitiesOfAssignment()).hasSize(1)
                .extracting(Activity::getEstado)
                .containsExactly(ActivityStatus.BORRADOR);
    }

    @Test
    void theProfessorCreatesAPublishedActivity() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activity("Informe final", "Entrega el informe", DUE_DATE, "PUBLICADA")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PUBLICADA"));
    }

    @Test
    void anInvalidActivityStatusIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activity("Taller", "Descripcion", DUE_DATE, "DESCONOCIDO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void anActivityWithoutTitleOrDueDateIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Sin titulo\",\"status\":\"BORRADOR\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void creatingAnActivityOnAForeignAssignmentIsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + foreignAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activity("Taller", "Descripcion", DUE_DATE, "BORRADOR")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void publishingAnActivityIsIdempotent() throws Exception {
        Activity draft = academic.activity(ownAssignment, "Taller de ecuaciones", DUE_DATE, ActivityStatus.BORRADOR);

        mockMvc.perform(patch("/api/v1/activities/" + draft.getId() + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(draft.getId()))
                .andExpect(jsonPath("$.status").value("PUBLICADA"));

        // Publishing an already published activity answers 200 again and never fails.
        mockMvc.perform(patch("/api/v1/activities/" + draft.getId() + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLICADA"));

        assertThat(activitiesOfAssignment()).hasSize(1);
        assertThat(activityRepository.findById(draft.getId()).orElseThrow().getEstado())
                .isEqualTo(ActivityStatus.PUBLICADA);
    }

    @Test
    void publishingAnActivityOfAnotherProfessorIsNotFound() throws Exception {
        Activity foreign = academic.activity(foreignAssignment, "Taller ajeno", DUE_DATE, ActivityStatus.BORRADOR);

        mockMvc.perform(patch("/api/v1/activities/" + foreign.getId() + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(patch("/api/v1/activities/999999/publish")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    // --------------------------------------------------------------- submissions

    @Test
    void theProfessorListsTheSubmissionsOfAnActivity() throws Exception {
        Activity activity = academic.activity(ownAssignment, "Taller de ecuaciones", DUE_DATE, ActivityStatus.PUBLICADA);
        academic.submission(activity, luis, new BigDecimal("4.5"));
        academic.submission(activity, ana, null);

        // The list is ordered by last name: Gomez (Luis) before Restrepo (Ana).
        mockMvc.perform(get("/api/v1/activities/" + activity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activity.id").value(activity.getId()))
                .andExpect(jsonPath("$.activity.title").value("Taller de ecuaciones"))
                .andExpect(jsonPath("$.activity.dueDate").value("2026-05-30"))
                .andExpect(jsonPath("$.activity.type").value("TAREA"))
                .andExpect(jsonPath("$.submissions.length()").value(2))
                .andExpect(jsonPath("$.submissions[0].studentId").value(luis.getId()))
                .andExpect(jsonPath("$.submissions[0].studentName").value("Luis Gomez"))
                .andExpect(jsonPath("$.submissions[0].submittedAt").value("2026-05-20T10:00:00"))
                .andExpect(jsonPath("$.submissions[0].content").value("Contenido entregado"))
                .andExpect(jsonPath("$.submissions[0].status").value("CALIFICADA"))
                .andExpect(jsonPath("$.submissions[0].grade").value(4.5))
                .andExpect(jsonPath("$.submissions[0].feedback").doesNotExist())
                .andExpect(jsonPath("$.submissions[1].studentId").value(ana.getId()))
                .andExpect(jsonPath("$.submissions[1].studentName").value("Ana Restrepo"))
                .andExpect(jsonPath("$.submissions[1].status").value("ENTREGADA"))
                .andExpect(jsonPath("$.submissions[1].grade").doesNotExist());
    }

    @Test
    void anEnrolledStudentWithoutADeliveryAppearsAsPending() throws Exception {
        Activity activity = academic.activity(ownAssignment, "Taller de ecuaciones", DUE_DATE, ActivityStatus.PUBLICADA);
        // Only Luis delivers: Ana stays enrolled without a delivery row.
        academic.submission(activity, luis, new BigDecimal("4.5"));

        mockMvc.perform(get("/api/v1/activities/" + activity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.submissions.length()").value(2))
                .andExpect(jsonPath("$.submissions[0].studentId").value(luis.getId()))
                .andExpect(jsonPath("$.submissions[0].status").value("CALIFICADA"))
                .andExpect(jsonPath("$.submissions[1].studentId").value(ana.getId()))
                .andExpect(jsonPath("$.submissions[1].status").value("PENDIENTE"))
                .andExpect(jsonPath("$.submissions[1].id").doesNotExist())
                .andExpect(jsonPath("$.submissions[1].submittedAt").doesNotExist())
                .andExpect(jsonPath("$.submissions[1].grade").doesNotExist());
    }

    @Test
    void listingTheSubmissionsOfAForeignActivityIsNotFound() throws Exception {
        Activity foreign = academic.activity(foreignAssignment, "Taller ajeno", DUE_DATE, ActivityStatus.PUBLICADA);

        mockMvc.perform(get("/api/v1/activities/" + foreign.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/activities/999999/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void theProfessorGradesASubmission() throws Exception {
        Activity activity = academic.activity(ownAssignment, "Taller de ecuaciones", DUE_DATE, ActivityStatus.PUBLICADA);
        Submission submission = academic.submission(activity, ana, null);

        mockMvc.perform(patch("/api/v1/submissions/" + submission.getId() + "/grade")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grade\":4.5,\"feedback\":\"Buen desarrollo del argumento.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(submission.getId()))
                .andExpect(jsonPath("$.status").value("CALIFICADA"))
                .andExpect(jsonPath("$.grade").value(4.5))
                .andExpect(jsonPath("$.feedback").value("Buen desarrollo del argumento."));

        Submission persisted = submissionRepository.findById(submission.getId()).orElseThrow();
        assertThat(persisted.getNota()).isEqualByComparingTo("4.5");
        assertThat(persisted.getObservacion()).isEqualTo("Buen desarrollo del argumento.");
    }

    @Test
    void anInvalidGradeIsRejected() throws Exception {
        Activity activity = academic.activity(ownAssignment, "Taller de ecuaciones", DUE_DATE, ActivityStatus.PUBLICADA);
        Submission submission = academic.submission(activity, ana, null);

        expectBadRequest("{\"grade\":5.5,\"feedback\":\"x\"}", submission);
        expectBadRequest("{\"grade\":-0.1,\"feedback\":\"x\"}", submission);
        // Two decimals: the scale of the contract is one.
        expectBadRequest("{\"grade\":4.25,\"feedback\":\"x\"}", submission);

        assertThat(submissionRepository.findById(submission.getId()).orElseThrow().getNota()).isNull();
    }

    @Test
    void gradingASubmissionOfAnotherProfessorIsNotFound() throws Exception {
        Activity foreign = academic.activity(foreignAssignment, "Taller ajeno", DUE_DATE, ActivityStatus.PUBLICADA);
        Submission foreignSubmission = academic.submission(foreign, ana, null);

        mockMvc.perform(patch("/api/v1/submissions/" + foreignSubmission.getId() + "/grade")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grade\":4.5,\"feedback\":\"x\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(patch("/api/v1/submissions/999999/grade")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grade\":4.5,\"feedback\":\"x\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    // --------------------------------------------------------------- assessments

    @Test
    void theProfessorCreatesAnAssessment() throws Exception {
        academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);

        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/assessments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assessment("Examen de algebra", 25, 2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Examen de algebra"))
                .andExpect(jsonPath("$.weight").value(25))
                .andExpect(jsonPath("$.period").value(2))
                .andExpect(jsonPath("$.active").value(true));

        assertThat(assessmentsOfAssignment()).hasSize(2);
    }

    @Test
    void anAssessmentThatExceedsTheActiveWeightLimitIsRejectedAtomically() throws Exception {
        academic.assessment(ownAssignment, "Parcial 1", 90, 1, true);

        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/assessments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assessment("Examen de algebra", 25, 2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("WEIGHT_LIMIT_EXCEEDED"));

        // The whole creation is rolled back: the assignment keeps exactly its previous assessment.
        assertThat(assessmentsOfAssignment()).hasSize(1);
    }

    @Test
    void anInactiveAssessmentDoesNotCountTowardsTheLimit() throws Exception {
        academic.assessment(ownAssignment, "Parcial 1", 60, 1, true);
        academic.assessment(ownAssignment, "Taller retirado", 50, 1, false);

        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/assessments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assessment("Examen de algebra", 40, 2)))
                .andExpect(status().isCreated());

        assertThat(assessmentsOfAssignment()).hasSize(3);
    }

    @Test
    void anOutOfRangeWeightIsRejected() throws Exception {
        expectBadRequest(assessment("Examen", 101, 2));
        expectBadRequest(assessment("Examen", -1, 2));
    }

    @Test
    void creatingAnAssessmentOnAForeignAssignmentIsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + foreignAssignment.getId() + "/assessments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assessment("Examen de algebra", 25, 2)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    // ------------------------------------------------- unified 100 % weight budget (F4 §1.2)

    @Test
    void anActivityThatWouldOverflowTheSharedBudgetIsRejectedAtomically() throws Exception {
        academic.assessment(ownAssignment, "Parcial 1", 60, 1, true);

        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activity("Taller ponderado", "Cuenta para el promedio", DUE_DATE, "BORRADOR", 50)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("WEIGHT_LIMIT_EXCEEDED"));

        // The activity is rolled back: the assignment keeps only its assessment.
        assertThat(activitiesOfAssignment()).isEmpty();
    }

    @Test
    void anAssessmentThatWouldOverflowTheBudgetFilledByActivitiesIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activity("Taller ponderado", "Cuenta para el promedio", DUE_DATE, "PUBLICADA", 70)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/assessments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assessment("Examen de algebra", 40, 2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("WEIGHT_LIMIT_EXCEEDED"));

        assertThat(assessmentsOfAssignment()).isEmpty();
    }

    @Test
    void anAssessmentAndAnActivityThatReachExactlyOneHundredAreAccepted() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/assessments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assessment("Examen de algebra", 60, 1)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activity("Taller ponderado", "Completa el 100", DUE_DATE, "PUBLICADA", 40)))
                .andExpect(status().isCreated());

        assertThat(activeWeightOfAssignment()).isEqualTo(100);
    }

    @Test
    void concurrentCreatesCannotExceedTheSharedBudget() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Long assignmentId = ownAssignment.getId();
        Long professorId = professor.user().getId();

        Callable<String> createAssessment = () -> {
            ready.countDown();
            start.await();
            try {
                assessmentService.create(assignmentId, professorId,
                        new AssessmentCreateRequest("Concurrente", 60, 1));
                return "OK";
            } catch (ApiException exception) {
                return exception.getErrorCode();
            }
        };
        Callable<String> createActivity = () -> {
            ready.countDown();
            start.await();
            try {
                activityService.create(assignmentId, professorId,
                        new ActivityCreateRequest("Concurrente", "Cuenta", DUE_DATE,
                                ActivityStatus.BORRADOR, null, 60));
                return "OK";
            } catch (ApiException exception) {
                return exception.getErrorCode();
            }
        };

        Future<String> assessmentOutcome = pool.submit(createAssessment);
        Future<String> activityOutcome = pool.submit(createActivity);
        ready.await();
        start.countDown();
        List<String> outcomes = List.of(assessmentOutcome.get(), activityOutcome.get());
        pool.shutdown();

        assertThat(outcomes).containsExactlyInAnyOrder("OK", "WEIGHT_LIMIT_EXCEEDED");
        assertThat(activeWeightOfAssignment()).isLessThanOrEqualTo(100);
    }

    // -------------------------------------------------------------------- grades

    @Test
    void theProfessorRecordsTheGradesOfAGroup() throws Exception {
        Assessment assessment = academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);

        mockMvc.perform(post("/api/v1/assessments/" + assessment.getId() + "/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(records(record(ana, "4.5"), record(luis, "3.0"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assessmentId").value(assessment.getId()))
                .andExpect(jsonPath("$.grades.length()").value(2));

        assertThat(gradesOf(assessment)).hasSize(2);
    }

    @Test
    void resubmittingABatchThatUpdatesAGradeAnswersOkAndNeverDuplicates() throws Exception {
        Assessment assessment = academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);
        Grade existing = academic.grade(assessment, ana, new BigDecimal("3.0"));

        mockMvc.perform(post("/api/v1/assessments/" + assessment.getId() + "/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(records(record(ana, "4.5"), record(luis, "3.0"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grades.length()").value(2));

        List<Grade> grades = gradesOf(assessment);
        assertThat(grades).hasSize(2);
        Grade anaGrade = grades.stream()
                .filter(grade -> grade.getStudent().getId().equals(ana.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(anaGrade.getId()).isEqualTo(existing.getId());
        assertThat(anaGrade.getNota()).isEqualByComparingTo("4.5");
    }

    @Test
    void aRepeatedStudentInTheBatchIsRejected() throws Exception {
        Assessment assessment = academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);

        mockMvc.perform(post("/api/v1/assessments/" + assessment.getId() + "/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(records(record(ana, "4.5"), record(ana, "3.0"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        assertThat(gradesOf(assessment)).isEmpty();
    }

    @Test
    void anInvalidGradeInTheBatchIsRejected() throws Exception {
        Assessment assessment = academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);

        expectBadRequest(records(record(ana, "5.5")), assessment);
        expectBadRequest(records(record(ana, "4.25")), assessment);
    }

    @Test
    void gradingAForeignAssessmentIsNotFound() throws Exception {
        Assessment foreign = academic.assessment(foreignAssignment, "Parcial ajeno", 40, 1, true);

        expectNotFound(records(record(ana, "4.5")), foreign);
        expectNotFound(records(record(ana, "4.5")), null);
    }

    @Test
    void gradingAnUnknownStudentIsNotFound() throws Exception {
        Assessment assessment = academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);

        mockMvc.perform(post("/api/v1/assessments/" + assessment.getId() + "/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"records\":[{\"studentId\":999999,\"grade\":4.5}]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void aStudentNotEnrolledInTheGroupIsRejectedAtomically() throws Exception {
        Assessment assessment = academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);
        Student marta = student("Marta", "Rios");

        mockMvc.perform(post("/api/v1/assessments/" + assessment.getId() + "/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(records(record(ana, "4.5"), record(marta, "3.0"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("STUDENT_NOT_ENROLLED"));

        // The whole batch is rejected: the enrolled student is not persisted either.
        assertThat(gradesOf(assessment)).isEmpty();
    }

    // -------------------------------------------------------------------- helpers

    private void givenWorld() {
        professor = users.teacher();
        otherProfessor = users.teacher();
        group = academic.group("8", "A", 2026);
        subject = academic.subject("Matemáticas");
        ownAssignment = academic.assignment(professor.user().getId(), group, subject);
        foreignAssignment = academic.assignment(otherProfessor.user().getId(), group,
                academic.subject("Lengua Castellana"));

        ana = student("Ana", "Restrepo");
        luis = student("Luis", "Gomez");
        academic.enrollment(ana, group, 1, EnrollmentStatus.ACTIVA);
        academic.enrollment(luis, group, 1, EnrollmentStatus.ACTIVA);
    }

    private Student student(String nombres, String apellidos) {
        String documento = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return studentRepository.save(
                new Student(DocumentType.TARJETA_IDENTIDAD, documento, nombres, apellidos, null, StudentStatus.ACTIVO));
    }

    private List<Activity> activitiesOfAssignment() {
        return activityRepository.findAll().stream()
                .filter(activity -> activity.getAssignment().getId().equals(ownAssignment.getId()))
                .toList();
    }

    private int activeWeightOfAssignment() {
        int assessments = assessmentsOfAssignment().stream()
                .filter(Assessment::isActiva)
                .mapToInt(Assessment::getPonderacion)
                .sum();
        int activities = activitiesOfAssignment().stream()
                .mapToInt(activity -> activity.getPonderacion() == null ? 0 : activity.getPonderacion())
                .sum();
        return assessments + activities;
    }

    private List<Assessment> assessmentsOfAssignment() {
        return assessmentRepository.findAll().stream()
                .filter(item -> item.getAssignment().getId().equals(ownAssignment.getId()))
                .toList();
    }

    private List<Grade> gradesOf(Assessment assessment) {
        return gradeRepository.findAll().stream()
                .filter(grade -> grade.getAssessment().getId().equals(assessment.getId()))
                .toList();
    }

    private void expectBadRequest(String body, Submission submission) throws Exception {
        mockMvc.perform(patch("/api/v1/submissions/" + submission.getId() + "/grade")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    private void expectBadRequest(String body) throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/assessments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    private void expectBadRequest(String body, Assessment assessment) throws Exception {
        mockMvc.perform(post("/api/v1/assessments/" + assessment.getId() + "/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    private void expectNotFound(String body, Assessment assessment) throws Exception {
        long id = assessment == null ? 999999 : assessment.getId();
        mockMvc.perform(post("/api/v1/assessments/" + id + "/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    private static String activity(String title, String description, LocalDate dueDate, String status) {
        return "{\"title\":\"" + title + "\",\"description\":\"" + description + "\",\"dueDate\":\"" + dueDate
                + "\",\"status\":\"" + status + "\"}";
    }

    private static String activity(String title, String description, LocalDate dueDate, String status, int weight) {
        return "{\"title\":\"" + title + "\",\"description\":\"" + description + "\",\"dueDate\":\"" + dueDate
                + "\",\"status\":\"" + status + "\",\"weight\":" + weight + "}";
    }

    private static String assessment(String name, int weight, int period) {
        return "{\"name\":\"" + name + "\",\"weight\":" + weight + ",\"period\":" + period + "}";
    }

    private static String records(String... records) {
        return "{\"records\":[" + String.join(",", records) + "]}";
    }

    private static String record(Student student, String grade) {
        return "{\"studentId\":" + student.getId() + ",\"grade\":" + grade + "}";
    }

    private String bearer(AccountFixture account) {
        return "Bearer " + token(account.user().getId());
    }

    private String token(Long usuarioId) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("sigea")
                .subject(String.valueOf(usuarioId))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600))
                .claim("scope", JwtTokenService.TEACHER_SCOPE)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

}
