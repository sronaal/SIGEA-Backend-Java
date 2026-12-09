package com.sigea.auth;

import com.sigea.auth.service.JwtTokenService;
import com.sigea.auth.service.PasswordPolicy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.sigea.students.DocumentType;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;
import com.sigea.students.StudentStatus;
import com.sigea.support.UserFixture;
import com.sigea.support.UserFixture.AccountFixture;
import com.sigea.users.repository.UserAccountRepository;
import com.sigea.users.UserRole;
import com.sigea.users.UserStatus;

/**
 * Wave 1: the credential login. A student and a teacher receive a session with their own scope;
 * an unknown e-mail, a wrong password and an inactive account answer the very same 401, so the
 * login never reveals whether an account exists; the failed attempts are rate limited.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordLoginIT {

    private static final String GENERIC_MESSAGE = "The credentials are not valid.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private UserFixture users;

    @BeforeEach
    void setUp() {
        users = new UserFixture(userAccountRepository, passwordEncoder);
    }

    @Test
    void aStudentLogsInAndReceivesAStudentSession() throws Exception {
        Student student = student();
        AccountFixture account = users.student(student);

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(account.correo(), account.password())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.scope").value("STUDENT"))
                .andExpect(jsonPath("$.role").value("ESTUDIANTE"))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(account.user().getId()))
                .andExpect(jsonPath("$.user.correo").value(account.correo()))
                .andExpect(jsonPath("$.user.rol").value("ESTUDIANTE"))
                .andExpect(jsonPath("$.user.nombres").value("Ana"))
                .andExpect(jsonPath("$.user.apellidos").value("Restrepo"))
                .andExpect(jsonPath("$.user.estudianteId").value(student.getId()))
                .andReturn();

        Jwt token = decode(result);
        assertThat(token.getSubject()).isEqualTo(String.valueOf(account.user().getId()));
        assertThat((Object) token.getClaim(JwtTokenService.STUDENT_ID_CLAIM)).isEqualTo(student.getId());
        assertThat((Object) token.getClaim("scope")).isEqualTo("STUDENT");
        assertThat((Object) token.getClaim("correo")).isNull();
    }

    @Test
    void aTeacherLogsInAndReceivesATeacherSession() throws Exception {
        AccountFixture account = users.teacher();

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(account.correo(), account.password())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("TEACHER"))
                .andExpect(jsonPath("$.role").value("PROFESOR"))
                .andExpect(jsonPath("$.user.rol").value("PROFESOR"))
                .andExpect(jsonPath("$.user.estudianteId").doesNotExist())
                .andReturn();

        Jwt token = decode(result);
        assertThat(token.getSubject()).isEqualTo(String.valueOf(account.user().getId()));
        assertThat((Object) token.getClaim(JwtTokenService.STUDENT_ID_CLAIM)).isNull();
        assertThat((Object) token.getClaim("scope")).isEqualTo("TEACHER");
    }

    @Test
    void aTeacherLogsInAndReceivesTheirOwnName() throws Exception {
        AccountFixture account = users.teacher("Andres", "Rodriguez");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(account.correo(), account.password())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("TEACHER"))
                .andExpect(jsonPath("$.user.nombres").value("Andres"))
                .andExpect(jsonPath("$.user.apellidos").value("Rodriguez"))
                .andExpect(jsonPath("$.user.estudianteId").doesNotExist());
    }

    @Test
    void anUnknownEmailIsRejectedWithTheGenericError() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("nadie@example.com", "Sigea#2026")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value(GENERIC_MESSAGE));
    }

    @Test
    void aWrongPasswordIsRejectedWithTheGenericError() throws Exception {
        AccountFixture account = users.teacher();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(account.correo(), "OtraClave#2026")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value(GENERIC_MESSAGE));
    }

    @Test
    void anInactiveAccountIsRejectedWithTheGenericError() throws Exception {
        AccountFixture account = users.account(UserRole.PROFESOR, UserStatus.INACTIVO, null);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(account.correo(), account.password())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value(GENERIC_MESSAGE));
    }

    @Test
    void theSixthAttemptInsideTheWindowIsRateLimited() throws Exception {
        AccountFixture account = users.teacher();

        for (int attempt = 1; attempt <= 5; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody(account.correo(), "ClaveIncorrecta#1")))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(account.correo(), account.password())))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("LOGIN_RATE_LIMITED"));
    }

    @Test
    void aMalformedBodyIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"no-es-un-correo\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void theSessionIdentityIsReadFromTheToken() throws Exception {
        AccountFixture account = users.teacher();

        String token = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(account.correo(), account.password())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String accessToken = readAccessToken(token);

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("TEACHER"))
                .andExpect(jsonPath("$.role").value("PROFESOR"))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(account.user().getId()))
                .andExpect(jsonPath("$.user.correo").value(account.correo()));
    }

    @Test
    void theIdentityOfAnAnonymousCallerIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    private Jwt decode(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        return jwtDecoder.decode(readAccessToken(body));
    }

    private String readAccessToken(String body) {
        int start = body.indexOf("\"accessToken\":\"") + "\"accessToken\":\"".length();
        int end = body.indexOf('"', start);
        return body.substring(start, end);
    }

    private String loginBody(String correo, String password) {
        return "{\"correo\":\"" + correo + "\",\"password\":\"" + password + "\"}";
    }

    /** A student with a run-unique document, because the column is globally unique. */
    private Student student() {
        String documento = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return studentRepository.save(new Student(DocumentType.TARJETA_IDENTIDAD, documento, "Ana", "Restrepo", null,
                StudentStatus.ACTIVO));
    }

}
