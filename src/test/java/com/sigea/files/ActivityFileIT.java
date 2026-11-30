package com.sigea.files;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;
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
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.attendance.repository.AttendanceRepository;
import com.sigea.auth.service.JwtTokenService;
import com.sigea.files.service.FileAttachmentPolicy;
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
 * The materials of an activity: the professor of the assignment uploads, lists and deletes them
 * through the token of the session, the batch contract (five files of ten megabytes, academic
 * document types) is enforced on the server, and every foreign or unknown resource answers 404,
 * never 403. The preview route resolves the material chain
 * {@code file -> activity -> assignment} for the owner and 404 for anybody else.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ActivityFileIT {

    private static final byte[] PDF_BODY = "Material de clase".getBytes();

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

    private AccountFixture ownerAccount;
    private AccountFixture strangerAccount;
    private AccountFixture studentAccount;
    private Student student;
    private Activity ownActivity;
    private Activity foreignActivity;

    @BeforeEach
    void setUp() {
        academic = new AcademicFixture(academicGroupRepository, subjectRepository, teacherAssignmentRepository,
                enrollmentRepository, assessmentRepository, gradeRepository, attendanceRepository,
                activityRepository, submissionRepository);
        users = new UserFixture(userAccountRepository, passwordEncoder);
        givenWorld();
    }

    // -------------------------------------------------------------------- materials

    @Test
    void theProfessorUploadsListsAndDeletesAMaterialOfItsOwnActivity() throws Exception {
        mockMvc.perform(multipart("/api/v1/activities/" + ownActivity.getId() + "/files")
                        .file(pdf("apuntes.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombreOriginal").value("apuntes.pdf"))
                .andExpect(jsonPath("$[0].mimeType").value("application/pdf"))
                .andExpect(jsonPath("$[0].id").isNumber());

        MvcResult listed = mockMvc.perform(get("/api/v1/activities/" + ownActivity.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombreOriginal").value("apuntes.pdf"))
                .andReturn();
        Long fileId = ((Number) JsonPath.read(listed.getResponse().getContentAsString(), "$[0].id")).longValue();

        mockMvc.perform(delete("/api/v1/activities/" + ownActivity.getId() + "/files/" + fileId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/activities/" + ownActivity.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void aMaterialOfAnotherProfessorOrAnUnknownActivityIsNotFound() throws Exception {
        mockMvc.perform(multipart("/api/v1/activities/" + foreignActivity.getId() + "/files")
                        .file(pdf("ajeno.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(multipart("/api/v1/activities/999999/files")
                        .file(pdf("desconocido.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/activities/" + foreignActivity.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(strangerAccount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/activities/999999/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(strangerAccount)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingAnAttachmentThatIsNotPartOfTheActivityIsNotFound() throws Exception {
        Long fileId = fileIdOf(ownActivity);

        mockMvc.perform(delete("/api/v1/activities/" + ownActivity.getId() + "/files/" + fileId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(strangerAccount)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void aStudentTokenIsForbiddenOnTheMaterialRoutes() throws Exception {
        mockMvc.perform(multipart("/api/v1/activities/" + ownActivity.getId() + "/files")
                        .file(pdf("estudiante.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(studentAccount, student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/activities/" + ownActivity.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(studentAccount, student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    // ----------------------------------------------------------- batch contract

    @Test
    void theBatchContractOfFiveFilesIsEnforcedOnMaterials() throws Exception {
        for (int index = 0; index < FileAttachmentPolicy.MAX_FILES_PER_DELIVERY; index++) {
            mockMvc.perform(multipart("/api/v1/activities/" + ownActivity.getId() + "/files")
                            .file(pdf("material-" + index + ".pdf"))
                            .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(multipart("/api/v1/activities/" + ownActivity.getId() + "/files")
                        .file(pdf("sexto.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void anOversizedOrDisallowedMaterialIsRejectedWithoutStoringAnything() throws Exception {
        byte[] oversized = new byte[(int) FileAttachmentPolicy.MAX_FILE_SIZE_BYTES + 1];
        mockMvc.perform(multipart("/api/v1/activities/" + ownActivity.getId() + "/files")
                        .file(new MockMultipartFile("file", "grande.pdf", "application/pdf", oversized))
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(multipart("/api/v1/activities/" + ownActivity.getId() + "/files")
                        .file(new MockMultipartFile("file", "programa.exe", "application/pdf", PDF_BODY))
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/api/v1/activities/" + ownActivity.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ------------------------------------------------------------------ preview

    @Test
    void theOwnerProfessorPreviewsItsMaterialAndForeignOnesAnswerNotFound() throws Exception {
        Long fileId = fileIdOf(ownActivity);

        mockMvc.perform(get("/api/v1/files/" + fileId + "/preview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("inline")))
                .andExpect(content().bytes(PDF_BODY));

        mockMvc.perform(get("/api/v1/files/" + fileId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(strangerAccount)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/files/" + fileId + "/preview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(studentAccount, student)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    // -------------------------------------------------------------------- helpers

    private void givenWorld() {
        ownerAccount = users.teacher("Raul", "Docente");
        strangerAccount = users.teacher("Otra", "Persona");
        student = student("Juan", "Perez");
        studentAccount = users.student(student);

        AcademicGroup group = academic.group("8", "A", 2026);
        Subject subject = academic.subject("Matematicas");
        TeacherAssignment ownAssignment = academic.assignment(ownerAccount.user().getId(), group, subject);
        academic.enrollment(student, group, 1, EnrollmentStatus.ACTIVA);
        ownActivity = academic.activity(ownAssignment, "Sesion de clase", LocalDate.now().plusDays(3),
                ActivityStatus.PUBLICADA);

        AcademicGroup otherGroup = academic.group("9", "B", 2026);
        TeacherAssignment foreignAssignment = academic.assignment(strangerAccount.user().getId(), otherGroup,
                academic.subject("Ciencias"));
        foreignActivity = academic.activity(foreignAssignment, "Material ajeno", LocalDate.now().plusDays(3),
                ActivityStatus.PUBLICADA);
    }

    /** Uploads one material to the own activity and returns the id the server assigned to it. */
    private Long fileIdOf(Activity activity) throws Exception {        mockMvc.perform(multipart("/api/v1/activities/" + activity.getId() + "/files")
                        .file(pdf("apuntes.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isCreated());
        MvcResult result = mockMvc.perform(get("/api/v1/activities/" + activity.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount)))
                .andExpect(status().isOk())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$[0].id")).longValue();
    }

    private Student student(String nombres, String apellidos) {
        String documento = "M" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return studentRepository.save(new Student(DocumentType.TARJETA_IDENTIDAD, documento, nombres, apellidos,
                null, StudentStatus.ACTIVO));
    }

    private static MockMultipartFile pdf(String filename) {
        return new MockMultipartFile("file", filename, "application/pdf", PDF_BODY);
    }

    private String bearer(AccountFixture account) {
        return bearer(account, null);
    }

    private String bearer(AccountFixture account, Student asStudent) {
        String scope = asStudent == null ? JwtTokenService.TEACHER_SCOPE : JwtTokenService.STUDENT_SCOPE;
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("sigea")
                .subject(String.valueOf(account.user().getId()))
                .issuedAt(java.time.Instant.now())
                .expiresAt(java.time.Instant.now().plusSeconds(600))
                .claim("scope", scope);
        if (asStudent != null) {
            claims.claim(JwtTokenService.STUDENT_ID_CLAIM, asStudent.getId());
        }
        return "Bearer " + jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

}
