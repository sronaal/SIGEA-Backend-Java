package com.sigea.guardianaccess;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
import com.sigea.academic.repository.SubjectRepository;
import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.repository.TeacherAssignmentRepository;
import com.sigea.activities.repository.ActivityRepository;
import com.sigea.activities.ActivityStatus;
import com.sigea.assessments.Assessment;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.attendance.repository.AttendanceRepository;
import com.sigea.attendance.AttendanceStatus;
import com.sigea.auth.service.JwtTokenService;
import com.sigea.common.mail.RecordingOtpMailSender;
import com.sigea.guardians.GuardianStudentLink;
import com.sigea.guardians.repository.GuardianStudentRepository;
import com.sigea.guardians.repository.GuardianRepository;
import com.sigea.grades.repository.GradeRepository;
import com.sigea.students.DocumentType;
import com.sigea.students.repository.StudentRepository;
import com.sigea.submissions.repository.SubmissionRepository;
import com.sigea.support.AcademicFixture;
import com.sigea.support.AuthFixture;

/**
 * Slices B6a/B6b/B6c: the three public routes of the guardian portal. The request is always the
 * same constant 202, the verification mints the read-only session and the profile is derived from
 * the token, never from an identifier sent by the client.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GuardianAccessIT {

    private static final String GENERIC_MESSAGE = "Si el documento corresponde a un estudiante con un "
            + "acudiente autorizado, enviaremos un código de verificación al contacto registrado.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecordingOtpMailSender mailSender;

    @Autowired
    private JwtTokenService tokenService;

    @Autowired
    private JwtEncoder jwtEncoder;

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

    private AuthFixture.StudentFixture student;
    private AuthFixture.GuardianFixture guardian;

    @BeforeEach
    void setUp() {
        mailSender.clear();
        AuthFixture fixture = authFixture();
        student = fixture.student(DocumentType.CEDULA_CIUDADANIA);
        guardian = fixture.guardian("María", "Pérez");
        fixture.link(student, guardian, true);
    }

    @Test
    void theRequestIsAcceptedAndTheCodeIsDelivered() throws Exception {
        mockMvc.perform(post("/api/v1/guardian-access/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(student.documento())))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(GENERIC_MESSAGE));

        assertThat(mailSender.last().orElseThrow().to()).isEqualTo(guardian.correoContacto());
        assertThat(mailSender.last().orElseThrow().code()).matches("\\d{6}");
    }

    @Test
    void theRequestOfAnUnknownDocumentIsIndistinguishable() throws Exception {
        mockMvc.perform(post("/api/v1/guardian-access/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody("999999999999")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(GENERIC_MESSAGE));

        assertThat(mailSender.sent()).isEmpty();
    }

    @Test
    void theRequestOfAStudentWithoutRelationshipIsIndistinguishable() throws Exception {
        AuthFixture fixture = authFixture();
        AuthFixture.StudentFixture orphan = fixture.student(DocumentType.TARJETA_IDENTIDAD);

        mockMvc.perform(post("/api/v1/guardian-access/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(orphan.documento())))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(GENERIC_MESSAGE));

        assertThat(mailSender.sent()).isEmpty();
    }

    @Test
    void aMalformedRequestIsRejectedWithTheErrorContract() throws Exception {
        mockMvc.perform(post("/api/v1/guardian-access/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDocumento\":\"CEDULA_CIUDADANIA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.path").value("/api/v1/guardian-access/request"));
    }

    @Test
    void aRequestInsideTheCooldownDoesNotSendANewCode() throws Exception {
        requestCode();
        mailSender.clear();

        mockMvc.perform(post("/api/v1/guardian-access/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(student.documento())))
                .andExpect(status().isAccepted());

        assertThat(mailSender.sent()).isEmpty();
    }

    @Test
    void theVerificationReturnsAReadOnlySession() throws Exception {
        requestCode();
        String code = mailSender.last().orElseThrow().code();

        mockMvc.perform(post("/api/v1/guardian-access/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(student.documento(), code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.scope").value("GUARDIAN_READONLY"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty());
    }

    @Test
    void aWrongCodeIsRejectedWithTheErrorContract() throws Exception {
        requestCode();

        mockMvc.perform(post("/api/v1/guardian-access/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(student.documento(), "000000")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("INVALID_OTP"))
                .andExpect(jsonPath("$.path").value("/api/v1/guardian-access/verify"));
    }

    @Test
    void theFifthFailedAttemptIsLocked() throws Exception {
        requestCode();

        for (int attempt = 1; attempt <= 4; attempt++) {
            mockMvc.perform(post("/api/v1/guardian-access/verify")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(verifyBody(student.documento(), "000000")))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/v1/guardian-access/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(student.documento(), "000000")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("TOO_MANY_ATTEMPTS"));
    }

    @Test
    void theProfileIsDerivedFromTheToken() throws Exception {
        AcademicGroup group = withAcademicData();
        requestCode();
        String token = sessionToken();

        mockMvc.perform(get("/api/v1/guardian-access/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.firstName").value("Ana"))
                .andExpect(jsonPath("$.student.lastName").value("Restrepo"))
                .andExpect(jsonPath("$.student.documentType").value("CEDULA_CIUDADANIA"))
                .andExpect(jsonPath("$.student.documentNumber").value(student.documento()))
                .andExpect(jsonPath("$.enrollment.academicYear").value(2026))
                .andExpect(jsonPath("$.enrollment.grade").value("8"))
                .andExpect(jsonPath("$.enrollment.group").value(group.getGrupo()))
                .andExpect(jsonPath("$.enrollment.period").value(2))
                .andExpect(jsonPath("$.metrics.generalAverage").value(4.4))
                .andExpect(jsonPath("$.metrics.averageStatus").value("DEFINITIVE"))
                .andExpect(jsonPath("$.metrics.attendancePercentage").value(80))
                .andExpect(jsonPath("$.metrics.attendanceStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.activities.length()").value(1))
                .andExpect(jsonPath("$.activities[0].status").value("PENDIENTE"))
                .andExpect(jsonPath("$.subjects.length()").value(1))
                .andExpect(jsonPath("$.subjects[0].subject").value(startsWith("Matematicas")))
                .andExpect(jsonPath("$.subjects[0].average").value(4.4))
                .andExpect(jsonPath("$.subjects[0].averageStatus").value("DEFINITIVE"))
                .andExpect(jsonPath("$.subjects[0].grades.length()").value(2))
                .andExpect(jsonPath("$.subjects[0].grades[0].origin").value("EVALUACION"))
                .andExpect(jsonPath("$.subjects[0].grades[0].submissionStatus").value(nullValue()))
                .andExpect(jsonPath("$.session.expiresAt").isNotEmpty());
    }

    @Test
    void theProfileIgnoresTheStudentSentByTheClient() throws Exception {
        withAcademicData();
        AuthFixture fixture = authFixture();
        AuthFixture.StudentFixture other = fixture.student(DocumentType.CEDULA_CIUDADANIA);
        String token = sessionToken();

        mockMvc.perform(get("/api/v1/guardian-access/profile")
                        .param("estudianteId", String.valueOf(other.student().getId()))
                        .param("studentId", String.valueOf(other.student().getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.documentNumber").value(student.documento()));
    }

    @Test
    void theProfileWithoutATokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/guardian-access/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.path").value("/api/v1/guardian-access/profile"));
    }

    @Test
    void aTokenWithoutTheGuardianScopeIsForbidden() throws Exception {
        String token = tokenWithScope("OTRO_ALCANCE");

        mockMvc.perform(get("/api/v1/guardian-access/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.path").value("/api/v1/guardian-access/profile"));
    }

    @Test
    void aRevokedRelationshipIsForbidden() throws Exception {
        GuardianStudentLink link = guardianStudentRepository
                .findActiveByStudentDocument(DocumentType.CEDULA_CIUDADANIA, student.documento()).get(0);
        guardianStudentRepository.delete(link);
        String token = sessionToken();

        mockMvc.perform(get("/api/v1/guardian-access/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void aStudentWithoutActiveEnrollmentHasUnavailableMetrics() throws Exception {
        String token = sessionToken();

        mockMvc.perform(get("/api/v1/guardian-access/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollment.academicYear").value(nullValue()))
                .andExpect(jsonPath("$.metrics.averageStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.metrics.generalAverage").value(nullValue()))
                .andExpect(jsonPath("$.metrics.attendanceStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.activities.length()").value(0));
    }

    private AcademicGroup withAcademicData() {
        AcademicFixture academic = academicFixture();
        AcademicGroup group = academic.group("8", "A", 2026);
        TeacherAssignment assignment = academic.assignment(group, academic.subject("Matematicas"));
        academic.enrollment(student.student(), group, 2, EnrollmentStatus.ACTIVA);
        Assessment first = academic.assessment(assignment, "Parcial", 60, 2, true);
        Assessment second = academic.assessment(assignment, "Trabajo", 40, 2, true);
        academic.grade(first, student.student(), new BigDecimal("4.0"));
        academic.grade(second, student.student(), new BigDecimal("5.0"));
        academic.attendance(student.student(), assignment, LocalDate.of(2026, 5, 4), AttendanceStatus.PRESENTE);
        academic.attendance(student.student(), assignment, LocalDate.of(2026, 5, 5), AttendanceStatus.PRESENTE);
        academic.attendance(student.student(), assignment, LocalDate.of(2026, 5, 6), AttendanceStatus.PRESENTE);
        academic.attendance(student.student(), assignment, LocalDate.of(2026, 5, 7), AttendanceStatus.PRESENTE);
        academic.attendance(student.student(), assignment, LocalDate.of(2026, 5, 8), AttendanceStatus.AUSENTE);
        academic.activity(assignment, "Tarea 1", LocalDate.of(2026, 5, 22), ActivityStatus.PUBLICADA);
        return group;
    }

    private void requestCode() throws Exception {
        mockMvc.perform(post("/api/v1/guardian-access/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(student.documento())))
                .andExpect(status().isAccepted());
    }

    private String sessionToken() {
        return tokenService.mint(student.student().getId(), guardian.guardian().getId()).value();
    }

    private String tokenWithScope(String scope) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("sigea")
                .subject(String.valueOf(student.student().getId()))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .claim("gid", guardian.guardian().getId())
                .claim("scope", scope)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private String requestBody(String numeroDocumento) {
        return "{\"tipoDocumento\":\"CEDULA_CIUDADANIA\",\"numeroDocumento\":\"" + numeroDocumento + "\"}";
    }

    private String verifyBody(String numeroDocumento, String codigo) {
        return "{\"tipoDocumento\":\"CEDULA_CIUDADANIA\",\"numeroDocumento\":\"" + numeroDocumento
                + "\",\"codigo\":\"" + codigo + "\"}";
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
