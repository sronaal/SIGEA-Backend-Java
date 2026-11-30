package com.sigea.teacherworkspace;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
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
import com.sigea.activities.repository.ActivityRepository;
import com.sigea.activities.ActivityStatus;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.auth.service.JwtTokenService;
import com.sigea.grades.repository.GradeRepository;
import com.sigea.students.DocumentType;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;
import com.sigea.students.StudentStatus;
import com.sigea.support.AcademicFixture;
import com.sigea.support.UserFixture;
import com.sigea.support.UserFixture.AccountFixture;
import com.sigea.users.repository.UserAccountRepository;

/**
 * Wave 5: the academic read-models of the teacher workspace. The professor reads the activities,
 * the assessments with their accumulated active weight and the grades of an assessment from the
 * real rows of MySQL. A resource of another professor answers 404, never 403, and a student token
 * cannot reach the teacher read-models.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TeacherAcademicReadIT {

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

    private AcademicFixture academic;
    private UserFixture users;

    private AccountFixture professor;
    private AccountFixture otherProfessor;
    private AcademicGroup group;
    private TeacherAssignment ownAssignment;
    private TeacherAssignment foreignAssignment;
    private Student ana;
    private Student luis;
    private Student retired;

    @BeforeEach
    void setUp() {
        academic = new AcademicFixture(academicGroupRepository, subjectRepository, teacherAssignmentRepository,
                enrollmentRepository, assessmentRepository, gradeRepository, null, activityRepository, null);
        users = new UserFixture(userAccountRepository, passwordEncoder);
        givenWorld();
    }

    // --------------------------------------------------------------- activities

    @Test
    void theProfessorListsEveryActivityOfTheAssignmentInDueDateOrder() throws Exception {
        academic.activity(ownAssignment, "Taller de repaso", LocalDate.of(2026, 5, 12),
                ActivityStatus.PUBLICADA);
        academic.activity(ownAssignment, "Taller inicial", LocalDate.of(2026, 5, 10),
                ActivityStatus.PUBLICADA);
        academic.activity(ownAssignment, "Taller final", LocalDate.of(2026, 5, 12), ActivityStatus.BORRADOR);
        // An activity of another professor must never leak into the list.
        academic.activity(foreignAssignment, "Taller ajeno", LocalDate.of(2026, 5, 11),
                ActivityStatus.PUBLICADA);

        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentId").value(ownAssignment.getId()))
                .andExpect(jsonPath("$.activities.length()").value(3))
                .andExpect(jsonPath("$.activities[0].title").value("Taller inicial"))
                .andExpect(jsonPath("$.activities[0].description").value("Descripcion de la actividad"))
                .andExpect(jsonPath("$.activities[0].dueDate").value("2026-05-10"))
                .andExpect(jsonPath("$.activities[0].status").value("PUBLICADA"))
                .andExpect(jsonPath("$.activities[1].title").value("Taller de repaso"))
                .andExpect(jsonPath("$.activities[1].status").value("PUBLICADA"))
                .andExpect(jsonPath("$.activities[2].title").value("Taller final"))
                .andExpect(jsonPath("$.activities[2].status").value("BORRADOR"));
    }

    @Test
    void anAssignmentWithoutActivitiesAnswersAnEmptyList() throws Exception {
        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentId").value(ownAssignment.getId()))
                .andExpect(jsonPath("$.activities.length()").value(0));
    }

    @Test
    void theProfessorCreatesAnActivityWithATypeAndFiltersTheListByIt() throws Exception {
        academic.activity(ownAssignment, "Tarea de la casa", LocalDate.of(2026, 5, 12),
                ActivityStatus.PUBLICADA);

        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"En clase\",\"description\":\"Trabajo en grupo\","
                                + "\"dueDate\":\"2026-05-13\",\"status\":\"PUBLICADA\","
                                + "\"type\":\"ACTIVIDAD\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("ACTIVIDAD"));

        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/activities?type=ACTIVIDAD")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activities.length()").value(1))
                .andExpect(jsonPath("$.activities[0].title").value("En clase"))
                .andExpect(jsonPath("$.activities[0].type").value("ACTIVIDAD"));

        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/activities?type=TAREA")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activities.length()").value(1))
                .andExpect(jsonPath("$.activities[0].title").value("Tarea de la casa"))
                .andExpect(jsonPath("$.activities[0].type").value("TAREA"));

        // Without the parameter the whole list comes back, drafts included.
        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activities.length()").value(2));
    }

    // -------------------------------------------------------------- assessments

    @Test
    void theProfessorListsEveryAssessmentWithTheAccumulatedActiveWeight() throws Exception {
        academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);
        academic.assessment(ownAssignment, "Taller retirado", 60, 1, false);
        academic.assessment(ownAssignment, "Quiz", 10, 2, true);

        // 40 + 10: the inactive 60 does not count towards the accumulated weight.
        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/assessments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentId").value(ownAssignment.getId()))
                .andExpect(jsonPath("$.accumulatedWeight").value(50))
                .andExpect(jsonPath("$.assessments.length()").value(3))
                .andExpect(jsonPath("$.assessments[0].name").value("Parcial 1"))
                .andExpect(jsonPath("$.assessments[0].weight").value(40))
                .andExpect(jsonPath("$.assessments[0].period").value(1))
                .andExpect(jsonPath("$.assessments[0].active").value(true))
                .andExpect(jsonPath("$.assessments[1].name").value("Taller retirado"))
                .andExpect(jsonPath("$.assessments[1].weight").value(60))
                .andExpect(jsonPath("$.assessments[1].active").value(false))
                .andExpect(jsonPath("$.assessments[2].name").value("Quiz"))
                .andExpect(jsonPath("$.assessments[2].weight").value(10))
                .andExpect(jsonPath("$.assessments[2].period").value(2))
                .andExpect(jsonPath("$.assessments[2].active").value(true));
    }

    @Test
    void anAssignmentWithoutAssessmentsHasZeroAccumulatedWeight() throws Exception {
        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/assessments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accumulatedWeight").value(0))
                .andExpect(jsonPath("$.assessments.length()").value(0));
    }

    // ------------------------------------------------------------------- grades

    @Test
    void theProfessorListsTheGradesOfTheActiveStudents() throws Exception {
        var assessment = academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);
        academic.grade(assessment, ana, new BigDecimal("4.5"));
        // The retired student is not part of the group any more, even with a grade.
        academic.grade(assessment, retired, new BigDecimal("5.0"));

        // Ordered by last name: Gomez (Luis, without grade) before Restrepo (Ana, graded).
        mockMvc.perform(get("/api/v1/assessments/" + assessment.getId() + "/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assessmentId").value(assessment.getId()))
                .andExpect(jsonPath("$.records.length()").value(2))
                .andExpect(jsonPath("$.records[0].studentId").value(luis.getId()))
                .andExpect(jsonPath("$.records[0].studentName").value("Luis Gomez"))
                .andExpect(jsonPath("$.records[0].grade").value(nullValue()))
                .andExpect(jsonPath("$.records[1].studentId").value(ana.getId()))
                .andExpect(jsonPath("$.records[1].studentName").value("Ana Restrepo"))
                .andExpect(jsonPath("$.records[1].grade").value(4.5));
    }

    // -------------------------------------------------------------------- 404s

    @Test
    void aForeignOrUnknownAssignmentIsNotFoundOnTheReadModels() throws Exception {
        expectAssignmentNotFound(foreignAssignment.getId(), "/activities");
        expectAssignmentNotFound(999999L, "/activities");
        expectAssignmentNotFound(foreignAssignment.getId(), "/assessments");
        expectAssignmentNotFound(999999L, "/assessments");
    }

    @Test
    void aForeignOrUnknownAssessmentIsNotFoundOnTheGradesReadModel() throws Exception {
        var foreignAssessment = academic.assessment(foreignAssignment, "Parcial ajeno", 40, 1, true);

        expectGradesNotFound(foreignAssessment.getId());
        expectGradesNotFound(999999L);
    }

    // -------------------------------------------------------------------- scope

    @Test
    void aStudentTokenIsForbiddenOnTheTeacherReadModels() throws Exception {
        var assessment = academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);

        expectForbidden("/api/v1/assignments/" + ownAssignment.getId() + "/activities");
        expectForbidden("/api/v1/assignments/" + ownAssignment.getId() + "/assessments");
        expectForbidden("/api/v1/assessments/" + assessment.getId() + "/grades");
    }

    // ----------------------------------------------------------------- helpers

    private void givenWorld() {
        professor = users.teacher();
        otherProfessor = users.teacher();
        group = academic.group("8", "A", 2026);
        Subject subject = academic.subject("Matemáticas");
        ownAssignment = academic.assignment(professor.user().getId(), group, subject);
        foreignAssignment = academic.assignment(otherProfessor.user().getId(), group,
                academic.subject("Lengua Castellana"));

        ana = student("Ana", "Restrepo");
        luis = student("Luis", "Gomez");
        retired = student("Marta", "Rios");
        academic.enrollment(ana, group, 1, EnrollmentStatus.ACTIVA);
        academic.enrollment(luis, group, 1, EnrollmentStatus.ACTIVA);
        academic.enrollment(retired, group, 1, EnrollmentStatus.INACTIVA);
    }

    private Student student(String nombres, String apellidos) {
        String documento = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return studentRepository.save(
                new Student(DocumentType.TARJETA_IDENTIDAD, documento, nombres, apellidos, null, StudentStatus.ACTIVO));
    }

    private void expectAssignmentNotFound(Long assignmentId, String suffix) throws Exception {
        mockMvc.perform(get("/api/v1/assignments/" + assignmentId + suffix)
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    private void expectGradesNotFound(Long assessmentId) throws Exception {
        mockMvc.perform(get("/api/v1/assessments/" + assessmentId + "/grades")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    private void expectForbidden(String path) throws Exception {
        mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearerStudent()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    private String bearer(AccountFixture account) {
        return "Bearer " + token(account.user().getId(), JwtTokenService.TEACHER_SCOPE);
    }

    private String bearerStudent() {
        return "Bearer " + token(1L, JwtTokenService.STUDENT_SCOPE);
    }

    private String token(Long usuarioId, String scope) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("sigea")
                .subject(String.valueOf(usuarioId))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600))
                .claim("scope", scope)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

}
