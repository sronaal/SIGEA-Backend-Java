package com.sigea.teacherworkspace;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.sigea.attendance.repository.AttendanceRepository;
import com.sigea.attendance.AttendanceStatus;
import com.sigea.activities.repository.ActivityRepository;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.auth.service.JwtTokenService;
import com.sigea.grades.repository.GradeRepository;
import com.sigea.students.DocumentType;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;
import com.sigea.students.StudentStatus;
import com.sigea.submissions.repository.SubmissionRepository;
import com.sigea.support.AcademicFixture;
import com.sigea.support.UserFixture;
import com.sigea.support.UserFixture.AccountFixture;
import com.sigea.users.repository.UserAccountRepository;

/**
 * Wave 2: the classroom of the teacher. The professor sees only its own teaching assignments and
 * the students of those assignments; an assignment of another professor answers 404 and never
 * reveals its existence.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TeacherWorkspaceIT {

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

    private AccountFixture professor;
    private AccountFixture otherProfessor;
    private AcademicGroup group;
    private Subject subject;
    private TeacherAssignment ownAssignment;
    private TeacherAssignment foreignAssignment;

    @BeforeEach
    void setUp() {
        academic = new AcademicFixture(academicGroupRepository, subjectRepository, teacherAssignmentRepository,
                enrollmentRepository, assessmentRepository, gradeRepository, attendanceRepository, activityRepository,
                submissionRepository);
        users = new UserFixture(userAccountRepository, passwordEncoder);
    }

    @Test
    void theProfessorSeesOnlyItsOwnAssignments() throws Exception {
        givenWorld();

        mockMvc.perform(get("/api/v1/teachers/me/assignments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignments.length()").value(1))
                .andExpect(jsonPath("$.assignments[0].id").value(ownAssignment.getId()))
                .andExpect(jsonPath("$.assignments[0].subject").value(subject.getNombre()))
                .andExpect(jsonPath("$.assignments[0].grade").value(group.getGrado()))
                .andExpect(jsonPath("$.assignments[0].group").value(group.getGrupo()))
                .andExpect(jsonPath("$.assignments[0].academicYear").value(group.getAnioLectivo()))
                .andExpect(jsonPath("$.assignments[0].period").value(1))
                .andExpect(jsonPath("$.assignments[0].studentCount").value(2));
    }

    @Test
    void aProfessorWithoutAssignmentsSeesAnEmptyList() throws Exception {
        AccountFixture lonely = users.teacher();

        mockMvc.perform(get("/api/v1/teachers/me/assignments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lonely)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignments.length()").value(0));
    }

    @Test
    void theStudentsOfAnOwnedAssignmentAreListed() throws Exception {
        givenWorld();

        // The list is ordered by last name: Gomez (Luis) before Restrepo (Ana). The retired
        // student (Marta) is not part of it, because her enrollment is not active.
        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/students")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignment.id").value(ownAssignment.getId()))
                .andExpect(jsonPath("$.assignment.subject").value(subject.getNombre()))
                .andExpect(jsonPath("$.students.length()").value(2))
                .andExpect(jsonPath("$.students[0].nombres").value("Luis"))
                .andExpect(jsonPath("$.students[0].average").value(4.0))
                .andExpect(jsonPath("$.students[0].averageStatus").value("PROVISIONAL"))
                .andExpect(jsonPath("$.students[0].attendancePercentage").value(100))
                .andExpect(jsonPath("$.students[1].nombres").value("Ana"))
                .andExpect(jsonPath("$.students[1].apellidos").value("Restrepo"))
                .andExpect(jsonPath("$.students[1].average").value(3.9))
                .andExpect(jsonPath("$.students[1].averageStatus").value("DEFINITIVE"))
                .andExpect(jsonPath("$.students[1].attendancePercentage").value(75));
    }

    @Test
    void anAssignmentOfAnotherProfessorIsNotFound() throws Exception {
        givenWorld();

        mockMvc.perform(get("/api/v1/assignments/" + foreignAssignment.getId() + "/students")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void anUnknownAssignmentIsNotFound() throws Exception {
        givenWorld();

        mockMvc.perform(get("/api/v1/assignments/999999/students")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void withoutASessionTheRouteIsUnauthorized() throws Exception {
        givenWorld();

        mockMvc.perform(get("/api/v1/teachers/me/assignments"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/students"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void aStudentTokenIsForbidden() throws Exception {
        givenWorld();

        mockMvc.perform(get("/api/v1/teachers/me/assignments")
                        .header(HttpHeaders.AUTHORIZATION, bearerStudent()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    /**
     * The world of the test: a professor with a group of three students (one of them retired), two
     * assessments that add up to 100% and the attendance of the sessions.
     */
    private void givenWorld() {
        professor = users.teacher();
        otherProfessor = users.teacher();
        group = academic.group("8", "A", 2026);
        subject = academic.subject("Matemáticas");
        ownAssignment = academic.assignment(professor.user().getId(), group, subject);
        foreignAssignment = academic.assignment(otherProfessor.user().getId(), group,
                academic.subject("Lengua Castellana"));

        Student ana = student("Ana", "Restrepo");
        Student luis = student("Luis", "Gomez");
        Student retired = student("Marta", "Rios");
        // The period of the group (1) and the number of enrolled students (2) differ on purpose:
        // a swapped column would go unnoticed otherwise.
        academic.enrollment(ana, group, 1, EnrollmentStatus.ACTIVA);
        academic.enrollment(luis, group, 1, EnrollmentStatus.ACTIVA);
        academic.enrollment(retired, group, 1, EnrollmentStatus.INACTIVA);

        var parcial = academic.assessment(ownAssignment, "Parcial 1", 40, 1, true);
        var trabajo = academic.assessment(ownAssignment, "Trabajo en clase", 60, 1, true);
        academic.grade(parcial, ana, new BigDecimal("4.5"));
        academic.grade(trabajo, ana, new BigDecimal("3.5"));
        academic.grade(parcial, luis, new BigDecimal("4.0"));

        academic.attendance(ana, ownAssignment, LocalDate.of(2026, 5, 4), AttendanceStatus.PRESENTE);
        academic.attendance(ana, ownAssignment, LocalDate.of(2026, 5, 5), AttendanceStatus.PRESENTE);
        academic.attendance(ana, ownAssignment, LocalDate.of(2026, 5, 6), AttendanceStatus.TARDE);
        academic.attendance(ana, ownAssignment, LocalDate.of(2026, 5, 7), AttendanceStatus.AUSENTE);
        academic.attendance(luis, ownAssignment, LocalDate.of(2026, 5, 4), AttendanceStatus.PRESENTE);
        academic.attendance(luis, ownAssignment, LocalDate.of(2026, 5, 5), AttendanceStatus.PRESENTE);
    }

    private Student student(String nombres, String apellidos) {
        String documento = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return studentRepository.save(
                new Student(DocumentType.TARJETA_IDENTIDAD, documento, nombres, apellidos, null, StudentStatus.ACTIVO));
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
