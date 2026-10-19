package com.sigea.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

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

/**
 * Slice B3b: the bearer chain. A missing, malformed, altered or expired token is rejected with
 * the central {@code ApiError} contract, and a token without the guardian scope is forbidden.
 */
@SpringBootTest
@AutoConfigureMockMvc
class JwtSecurityIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Test
    void aMalformedTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/guardian-access/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.path").value("/api/v1/guardian-access/profile"));
    }

    @Test
    void anExpiredTokenIsUnauthorized() throws Exception {
        String token = token(Instant.now().minusSeconds(120), Instant.now().minusSeconds(60), "GUARDIAN_READONLY");

        mockMvc.perform(get("/api/v1/guardian-access/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void anAlteredSignatureIsUnauthorized() throws Exception {
        String token = token(Instant.now(), Instant.now().plusSeconds(600), "GUARDIAN_READONLY");
        String tampered = token.substring(0, token.lastIndexOf('.') + 1) + "aW52YWxpZC1zaWduYXR1cmU";

        mockMvc.perform(get("/api/v1/guardian-access/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void aTokenWithoutTheGuardianScopeIsForbidden() throws Exception {
        String token = token(Instant.now(), Instant.now().plusSeconds(600), "OTRO_ALCANCE");

        mockMvc.perform(get("/api/v1/guardian-access/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void thePublicGuardianRouteDoesNotRequireAToken() throws Exception {
        mockMvc.perform(post("/api/v1/guardian-access/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDocumento\":\"CEDULA_CIUDADANIA\",\"numeroDocumento\":\"1\"}"))
                .andExpect(status().isAccepted());
    }

    @Test
    void thePublicLoginRouteDoesNotRequireAToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"no-es-un-correo\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void aStudentTokenIsForbiddenOnATeacherRoute() throws Exception {
        String token = applicationToken(7L, "STUDENT");

        mockMvc.perform(get("/api/v1/teachers/me/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void aTeacherTokenIsForbiddenOnAStudentRoute() throws Exception {
        String token = applicationToken(7L, "TEACHER");

        mockMvc.perform(get("/api/v1/students/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void aGuardianTokenIsForbiddenOnTheApplicationRoutes() throws Exception {
        String token = token(Instant.now(), Instant.now().plusSeconds(600), "GUARDIAN_READONLY");

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    /**
     * The matcher order matters: the submission route belongs to the student and must be declared
     * before the teacher wildcard, otherwise the student could never deliver an activity. The
     * professor owns the {@code GET} of the deliveries of an activity, so a student {@code POST}
     * reaches the delivery handler and fails on its body validation, never on the scope matcher.
     */
    @Test
    void aStudentTokenReachesTheSubmissionRoute() throws Exception {
        String token = applicationToken(7L, "STUDENT");

        mockMvc.perform(post("/api/v1/activities/1/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void aTeacherTokenCannotReachTheSubmissionRoute() throws Exception {
        String token = applicationToken(7L, "TEACHER");

        mockMvc.perform(post("/api/v1/activities/1/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aRouteOfTheApplicationWithoutATokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/teachers/me/assignments"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("AUTHENTICATION_REQUIRED"));
    }

    private String token(Instant issuedAt, Instant expiresAt, String scope) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("sigea")
                .subject("1")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("gid", 1);
        if (scope != null) {
            claims.claim("scope", scope);
        }
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

    /** A token of the application: the subject is the account id and the scope is the role. */
    private String applicationToken(Long usuarioId, String scope) {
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
