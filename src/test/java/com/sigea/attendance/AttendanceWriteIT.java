package com.sigea.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.sigea.academic.AcademicGroup;
import com.sigea.academic.repository.AcademicGroupRepository;
import com.sigea.academic.repository.EnrollmentRepository;
import com.sigea.academic.EnrollmentStatus;
import com.sigea.academic.Subject;
import com.sigea.academic.repository.SubjectRepository;
import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.repository.TeacherAssignmentRepository;
import com.sigea.attendance.repository.AttendanceRepository;
import com.sigea.auth.service.JwtTokenService;
import com.sigea.students.DocumentType;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;
import com.sigea.students.StudentStatus;
import com.sigea.support.AcademicFixture;
import com.sigea.support.UserFixture;
import com.sigea.support.UserFixture.AccountFixture;
import com.sigea.users.repository.UserAccountRepository;

/**
 * Wave 3: the professor registers the attendance of a session of an assignment of its own. There
 * is one record per student, assignment and date; a second upload of the same date updates the
 * existing rows instead of duplicating them; a student not enrolled in the group is rejected with
 * a 409 and the whole batch is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AttendanceWriteIT {

    private static final LocalDate DATE = LocalDate.of(2026, 5, 28);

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
    private AttendanceRepository attendanceRepository;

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
    private Student marta;

    @BeforeEach
    void setUp() {
        academic = new AcademicFixture(academicGroupRepository, subjectRepository, teacherAssignmentRepository,
                enrollmentRepository, null, null, attendanceRepository, null, null);
        users = new UserFixture(userAccountRepository, passwordEncoder);
        givenWorld();
    }

    @Test
    void theProfessorRegistersTheAttendanceOfASession() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(DATE, record(ana, "PRESENTE"), record(luis, "AUSENTE"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignmentId").value(ownAssignment.getId()))
                .andExpect(jsonPath("$.date").value("2026-05-28"))
                .andExpect(jsonPath("$.records.length()").value(2))
                .andExpect(jsonPath("$.records[0].studentId").value(ana.getId()))
                .andExpect(jsonPath("$.records[0].status").value("PRESENTE"))
                .andExpect(jsonPath("$.records[1].studentId").value(luis.getId()))
                .andExpect(jsonPath("$.records[1].status").value("AUSENTE"));

        assertThat(attendanceOfDate())
                .hasSize(2)
                .extracting(Attendance::getEstado)
                .containsExactlyInAnyOrder(AttendanceStatus.PRESENTE, AttendanceStatus.AUSENTE);
    }

    @Test
    void aSecondUploadOfTheSameDateUpdatesInsteadOfDuplicating() throws Exception {
        saveAttendance(record(ana, "PRESENTE"));

        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(DATE, record(ana, "AUSENTE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records.length()").value(1))
                .andExpect(jsonPath("$.records[0].status").value("AUSENTE"));

        assertThat(attendanceOfDate()).hasSize(1);
        assertThat(attendanceOfDate().get(0).getEstado()).isEqualTo(AttendanceStatus.AUSENTE);
    }

    @Test
    void aBatchWithOneNewAndOneUpdatedRecordAnswersOk() throws Exception {
        saveAttendance(record(ana, "PRESENTE"));

        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(DATE, record(ana, "TARDE"), record(luis, "JUSTIFICADO"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records.length()").value(2));

        assertThat(attendanceOfDate()).hasSize(2);
    }

    @Test
    void anInvalidStatusIsRejected() throws Exception {
        expectBadRequest(batch(DATE, record(ana, "DESCONOCIDO")));
    }

    @Test
    void aMissingDateIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"records\":[" + record(ana, "PRESENTE") + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void anInvalidDateIsRejected() throws Exception {
        expectBadRequest(batch("2026-13-40", record(ana, "PRESENTE")));
        expectBadRequest(batch("28-05-2026", record(ana, "PRESENTE")));
    }

    @Test
    void anEmptyBatchIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"2026-05-28\",\"records\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void aStudentRepeatedInTheBatchIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(DATE, record(ana, "PRESENTE"), record(ana, "AUSENTE"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        assertThat(attendanceOfDate()).isEmpty();
    }

    @Test
    void aStudentNotEnrolledInTheGroupIsRejectedAtomically() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(DATE, record(ana, "PRESENTE"), record(marta, "AUSENTE"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("STUDENT_NOT_ENROLLED"));

        // The complete batch is rejected: nothing is persisted, not even the enrolled student.
        assertThat(attendanceOfDate()).isEmpty();
    }

    @Test
    void anAssignmentOfAnotherProfessorIsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + foreignAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(DATE, record(ana, "PRESENTE"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/assignments/" + foreignAssignment.getId() + "/attendance?date=" + DATE)
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void anUnknownAssignmentIsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/assignments/999999/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(DATE, record(ana, "PRESENTE"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void theAttendanceOfADateIsRead() throws Exception {
        academic.attendance(ana, ownAssignment, DATE, AttendanceStatus.PRESENTE);
        academic.attendance(luis, ownAssignment, DATE, AttendanceStatus.TARDE);
        academic.attendance(ana, ownAssignment, DATE.plusDays(1), AttendanceStatus.AUSENTE);

        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/attendance?date=" + DATE)
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentId").value(ownAssignment.getId()))
                .andExpect(jsonPath("$.date").value("2026-05-28"))
                .andExpect(jsonPath("$.records.length()").value(2))
                .andExpect(jsonPath("$.records[0].studentId").value(ana.getId()))
                .andExpect(jsonPath("$.records[0].status").value("PRESENTE"))
                .andExpect(jsonPath("$.records[1].studentId").value(luis.getId()))
                .andExpect(jsonPath("$.records[1].status").value("TARDE"));
    }

    @Test
    void theAttendanceOfADateWithoutRecordsIsEmpty() throws Exception {
        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/attendance?date=" + DATE)
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-05-28"))
                .andExpect(jsonPath("$.records.length()").value(0));
    }

    @Test
    void aMissingOrInvalidDateOnReadIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/api/v1/assignments/" + ownAssignment.getId() + "/attendance?date=2026-13-40")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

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
        marta = student("Marta", "Rios");
        academic.enrollment(ana, group, 1, EnrollmentStatus.ACTIVA);
        academic.enrollment(luis, group, 1, EnrollmentStatus.ACTIVA);
        academic.enrollment(marta, group, 1, EnrollmentStatus.INACTIVA);
    }

    private Student student(String nombres, String apellidos) {
        String documento = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return studentRepository.save(
                new Student(DocumentType.TARJETA_IDENTIDAD, documento, nombres, apellidos, null, StudentStatus.ACTIVO));
    }

    private void saveAttendance(String record) throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(DATE, record)))
                .andExpect(status().isCreated());
    }

    private void expectBadRequest(String body) throws Exception {
        mockMvc.perform(post("/api/v1/assignments/" + ownAssignment.getId() + "/attendance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(professor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    private List<Attendance> attendanceOfDate() {
        return attendanceRepository.findAll().stream()
                .filter(attendance -> attendance.getAssignment().getId().equals(ownAssignment.getId())
                        && attendance.getFecha().equals(DATE))
                .toList();
    }

    private static String batch(LocalDate date, String... records) {
        return batch(date.toString(), records);
    }

    private static String batch(String date, String... records) {
        return "{\"date\":\"" + date + "\",\"records\":[" + String.join(",", records) + "]}";
    }

    private static String record(Student student, String status) {
        return "{\"studentId\":" + student.getId() + ",\"status\":\"" + status + "\"}";
    }

    private String bearer(AccountFixture account) {
        return "Bearer " + token(account.user().getId(), JwtTokenService.TEACHER_SCOPE);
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
