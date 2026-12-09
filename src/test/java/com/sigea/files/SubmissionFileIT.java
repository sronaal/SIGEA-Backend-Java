package com.sigea.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;
import com.sigea.academic.repository.EnrollmentRepository;
import com.sigea.academic.EnrollmentStatus;
import com.sigea.activities.Activity;
import com.sigea.activities.repository.ActivityRepository;
import com.sigea.activities.ActivityStatus;
import com.sigea.attendance.repository.AttendanceRepository;
import com.sigea.auth.service.JwtTokenService;
import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.repository.TeacherAssignmentRepository;
import com.sigea.files.service.FileAttachmentPolicy;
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

import com.sigea.academic.AcademicGroup;
import com.sigea.academic.repository.AcademicGroupRepository;
import com.sigea.academic.Subject;
import com.sigea.academic.repository.SubjectRepository;
import com.sigea.assessments.repository.AssessmentRepository;

/**
 * Wave 6: the delivery attachments. The student uploads, lists, downloads and deletes the files of
 * its own deliveries through the token of the session, the professor reads the files of its own
 * assignments and every foreign or unknown resource answers 404, never 403. The batch contract
 * (five files of ten megabytes, academic document types) is enforced on the server.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SubmissionFileIT {

    private static final byte[] PDF_BODY = "Contenido del informe".getBytes();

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
    private AccountFixture juanAccount;
    private AccountFixture anaAccount;
    private Student juan;
    private Student ana;
    private Activity openActivity;
    private Activity gradedActivity;
    private Submission openSubmission;
    private Submission gradedSubmission;
    private Submission anaSubmission;

    @BeforeEach
    void setUp() {
        academic = new AcademicFixture(academicGroupRepository, subjectRepository, teacherAssignmentRepository,
                enrollmentRepository, assessmentRepository, gradeRepository, attendanceRepository,
                activityRepository, submissionRepository);
        users = new UserFixture(userAccountRepository, passwordEncoder);
        givenWorld();
    }

    // -------------------------------------------------------------------- upload

    @Test
    void theStudentUploadsOneAttachmentToItsOwnDelivery() throws Exception {
        mockMvc.perform(multipart("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .file(pdf("informe.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombreOriginal").value("informe.pdf"))
                .andExpect(jsonPath("$[0].mimeType").value("application/pdf"))
                .andExpect(jsonPath("$[0].tamanoBytes").value(PDF_BODY.length))
                .andExpect(jsonPath("$[0].id").isNumber());

        mockMvc.perform(get("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombreOriginal").value("informe.pdf"));
    }

    @Test
    void theStudentUploadsSeveralAttachmentsInOneRequest() throws Exception {
        mockMvc.perform(multipart("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .file(pdf("informe.pdf"))
                        .file(pdf("portada.png", "image/png"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nombreOriginal").value("informe.pdf"))
                .andExpect(jsonPath("$[1].nombreOriginal").value("portada.png"));

        mockMvc.perform(get("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void aSixthAttachmentIsRejected() throws Exception {
        for (int index = 1; index <= FileAttachmentPolicy.MAX_FILES_PER_DELIVERY; index++) {
            mockMvc.perform(multipart("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                            .file(pdf("informe-" + index + ".pdf"))
                            .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(multipart("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .file(pdf("demas.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(FileAttachmentPolicy.MAX_FILES_PER_DELIVERY));
    }

    @Test
    void anAttachmentLargerThanTenMegabytesIsRejected() throws Exception {
        MockMultipartFile oversized = new MockMultipartFile("file", "pesado.pdf", "application/pdf",
                new byte[(int) FileAttachmentPolicy.MAX_FILE_SIZE_BYTES + 1]);

        mockMvc.perform(multipart("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .file(oversized)
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void anEmptyAttachmentIsRejected() throws Exception {
        MockMultipartFile empty = new MockMultipartFile("file", "vacio.pdf", "application/pdf", new byte[0]);

        mockMvc.perform(multipart("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .file(empty)
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void anAttachmentOutsideTheAcademicDocumentSetIsRejected() throws Exception {
        MockMultipartFile executable = new MockMultipartFile("file", "instalador.exe", "application/x-msdownload",
                "binario".getBytes());

        mockMvc.perform(multipart("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .file(executable)
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void aGradedDeliveryCannotReceiveMoreAttachments() throws Exception {
        mockMvc.perform(multipart("/api/v1/students/me/deliveries/" + gradedSubmission.getId() + "/files")
                        .file(pdf("tarde.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("SUBMISSION_ALREADY_GRADED"));
    }

    @Test
    void anUnknownOrForeignDeliveryIsNotFoundForAnUpload() throws Exception {
        mockMvc.perform(multipart("/api/v1/students/me/deliveries/999999/files")
                        .file(pdf("fantasma.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(multipart("/api/v1/students/me/deliveries/" + anaSubmission.getId() + "/files")
                        .file(pdf("intruso.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    // --------------------------------------------------------------------- list

    @Test
    void theStudentListsOnlyTheAttachmentsOfItsOwnDelivery() throws Exception {
        upload(openSubmission, juanAccount, juan, pdf("mio.pdf"));

        mockMvc.perform(get("/api/v1/students/me/deliveries/" + anaSubmission.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/students/me/deliveries/999999/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isNotFound());
    }

    // -------------------------------------------------------------------- delete

    @Test
    void theStudentDeletesItsOwnAttachment() throws Exception {
        Long fileId = upload(openSubmission, juanAccount, juan, pdf("descartable.pdf"));

        mockMvc.perform(delete("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files/" + fileId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void anAttachmentOfAnotherDeliveryIsNotFoundForADelete() throws Exception {
        Long fileId = upload(openSubmission, juanAccount, juan, pdf("protegido.pdf"));

        // The student owns both deliveries, but the attachment is not part of the second one.
        mockMvc.perform(delete("/api/v1/students/me/deliveries/" + gradedSubmission.getId() + "/files/" + fileId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        // The foreign student cannot reach the attachment through its own delivery either.
        mockMvc.perform(delete("/api/v1/students/me/deliveries/" + anaSubmission.getId() + "/files/" + fileId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(anaAccount, ana)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    // ------------------------------------------------------- download and preview

    @Test
    void theStudentDownloadsItsOwnAttachmentAsAnAttachment() throws Exception {
        Long fileId = upload(openSubmission, juanAccount, juan, pdf("informe.pdf"));

        mockMvc.perform(get("/api/v1/files/" + fileId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(PDF_BODY))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("informe.pdf")))
                .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, PDF_BODY.length));
    }

    @Test
    void thePreviewOfTheSameFileIsServedInline() throws Exception {
        Long fileId = upload(openSubmission, juanAccount, juan, pdf("informe.pdf"));

        mockMvc.perform(get("/api/v1/files/" + fileId + "/preview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(PDF_BODY))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")));
    }

    @Test
    void aStudentCannotReadTheAttachmentOfAnotherStudent() throws Exception {
        Long fileId = upload(openSubmission, juanAccount, juan, pdf("confidencial.pdf"));

        mockMvc.perform(get("/api/v1/files/" + fileId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(anaAccount, ana)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/files/" + fileId + "/preview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(anaAccount, ana)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/files/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(juanAccount, juan)))
                .andExpect(status().isNotFound());
    }

    @Test
    void theProfessorDownloadsTheAttachmentOfItsOwnAssignment() throws Exception {
        Long fileId = upload(openSubmission, juanAccount, juan, pdf("informe.pdf"));

        mockMvc.perform(get("/api/v1/files/" + fileId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount, null)))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PDF_BODY))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")));

        mockMvc.perform(get("/api/v1/files/" + fileId + "/preview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount, null)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")));
    }

    @Test
    void aProfessorOfAnotherAssignmentGetsNotFoundOnDownload() throws Exception {
        Long fileId = upload(openSubmission, juanAccount, juan, pdf("informe.pdf"));

        mockMvc.perform(get("/api/v1/files/" + fileId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(strangerAccount, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    // ------------------------------------------------------------------ security

    @Test
    void anAnonymousRequestIsUnauthorizedOnTheAttachmentRoutes() throws Exception {
        mockMvc.perform(get("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/files/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aTeacherTokenIsForbiddenOnTheAttachmentRoutesOfTheStudent() throws Exception {
        mockMvc.perform(multipart("/api/v1/students/me/deliveries/" + openSubmission.getId() + "/files")
                        .file(pdf("del-profesor.pdf"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    // ------------------------------------------------- grading view of the professor

    @Test
    void theSubmissionListCarriesTheAttachmentsAndTheGradingAudit() throws Exception {
        Long fileId = upload(openSubmission, juanAccount, juan, pdf("calificado.pdf"));

        mockMvc.perform(patch("/api/v1/submissions/" + openSubmission.getId() + "/grade")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount, null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grade\":4.5,\"feedback\":\"Buen informe.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gradedAt").isNotEmpty())
                .andExpect(jsonPath("$.gradedBy").value(ownerAccount.user().getId()))
                .andExpect(jsonPath("$.files.length()").value(1))
                .andExpect(jsonPath("$.files[0].id").value(fileId));

        mockMvc.perform(get("/api/v1/activities/" + openActivity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.submissions.length()").value(1))
                .andExpect(jsonPath("$.submissions[0].status").value("CALIFICADA"))
                .andExpect(jsonPath("$.submissions[0].grade").value(4.5))
                .andExpect(jsonPath("$.submissions[0].gradedAt").isNotEmpty())
                .andExpect(jsonPath("$.submissions[0].gradedBy").value(ownerAccount.user().getId()))
                .andExpect(jsonPath("$.submissions[0].gradedByName").value("Raul Docente"))
                .andExpect(jsonPath("$.submissions[0].files.length()").value(1))
                .andExpect(jsonPath("$.submissions[0].files[0].nombreOriginal").value("calificado.pdf"))
                .andExpect(jsonPath("$.submissions[0].files[0].mimeType").value("application/pdf"));

        Submission persisted = submissionRepository.findById(openSubmission.getId()).orElseThrow();
        assertThat(persisted.getCalificadoEn()).isNotNull();
        assertThat(persisted.getCalificadoPor()).isEqualTo(ownerAccount.user().getId());
    }

    @Test
    void anUngradedDeliveryReportsNoGradingAudit() throws Exception {
        mockMvc.perform(get("/api/v1/activities/" + openActivity.getId() + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerAccount, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.submissions.length()").value(1))
                .andExpect(jsonPath("$.submissions[0].status").value("ENTREGADA"))
                .andExpect(jsonPath("$.submissions[0].gradedAt").doesNotExist())
                .andExpect(jsonPath("$.submissions[0].gradedBy").doesNotExist())
                .andExpect(jsonPath("$.submissions[0].files.length()").value(0));
    }

    // -------------------------------------------------------------------- helpers

    private void givenWorld() {
        ownerAccount = users.teacher("Raul", "Docente");
        strangerAccount = users.teacher("Otra", "Persona");
        juan = student("Juan", "Perez");
        juanAccount = users.student(juan);
        ana = student("Ana", "Gomez");
        anaAccount = users.student(ana);

        AcademicGroup group = academic.group("8", "A", 2026);
        Subject subject = academic.subject("Matematicas");
        TeacherAssignment ownAssignment = academic.assignment(ownerAccount.user().getId(), group, subject);
        academic.enrollment(juan, group, 1, EnrollmentStatus.ACTIVA);

        openActivity = academic.activity(ownAssignment, "Informe abierto", LocalDate.now().plusDays(3),
                ActivityStatus.PUBLICADA);
        gradedActivity = academic.activity(ownAssignment, "Taller calificado", LocalDate.now().plusDays(3),
                ActivityStatus.PUBLICADA);
        openSubmission = academic.submission(openActivity, juan, null);
        gradedSubmission = academic.submission(gradedActivity, juan, new BigDecimal("4.5"));

        // The world of another professor: a foreign student with its own delivery.
        AcademicGroup otherGroup = academic.group("9", "B", 2026);
        TeacherAssignment foreignAssignment = academic.assignment(strangerAccount.user().getId(), otherGroup,
                academic.subject("Ciencias"));
        academic.enrollment(ana, otherGroup, 1, EnrollmentStatus.ACTIVA);
        Activity foreignActivity = academic.activity(foreignAssignment, "Taller ajeno", LocalDate.now().plusDays(3),
                ActivityStatus.PUBLICADA);
        anaSubmission = academic.submission(foreignActivity, ana, null);
    }

    private Student student(String nombres, String apellidos) {
        String documento = "F" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return studentRepository.save(new Student(DocumentType.TARJETA_IDENTIDAD, documento, nombres, apellidos,
                null, StudentStatus.ACTIVO));
    }

    private static MockMultipartFile pdf(String filename) {
        return pdf(filename, "application/pdf");
    }

    private static MockMultipartFile pdf(String filename, String contentType) {
        return new MockMultipartFile("file", filename, contentType, PDF_BODY);
    }

    /** Uploads one file and returns the id the server assigned to it. */
    private Long upload(Submission submission, AccountFixture account, Student student,
            MockMultipartFile file) throws Exception {
        MvcResult result = mockMvc.perform(
                        multipart("/api/v1/students/me/deliveries/" + submission.getId() + "/files")
                                .file(file)
                                .header(HttpHeaders.AUTHORIZATION, bearer(account, student)))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$[0].id")).longValue();
    }

    private String bearer(AccountFixture account, Student student) {
        String scope = student == null ? JwtTokenService.TEACHER_SCOPE : JwtTokenService.STUDENT_SCOPE;
        Long estudianteId = student == null ? null : student.getId();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("sigea")
                .subject(String.valueOf(account.user().getId()))
                .issuedAt(java.time.Instant.now())
                .expiresAt(java.time.Instant.now().plusSeconds(600))
                .claim("scope", scope);
        if (estudianteId != null) {
            claims.claim(JwtTokenService.STUDENT_ID_CLAIM, estudianteId);
        }
        return "Bearer " + jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

}
