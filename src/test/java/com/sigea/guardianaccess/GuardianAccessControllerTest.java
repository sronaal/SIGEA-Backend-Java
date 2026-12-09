package com.sigea.guardianaccess;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.sigea.auth.SessionToken;
import com.sigea.common.exception.ApiException;
import com.sigea.guardianaccess.controller.GuardianAccessController;
import com.sigea.guardianaccess.service.GuardianAccessService;

/**
 * MVC slice of the guardian portal: the mapping of the two public routes and the error contract
 * they share with the rest of the API.
 */
@WebMvcTest(controllers = GuardianAccessController.class)
@AutoConfigureMockMvc(addFilters = false)
class GuardianAccessControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GuardianAccessService guardianAccessService;

    @Test
    void theRequestAlwaysAnswersTheSameGenericBody() throws Exception {
        mockMvc.perform(post("/api/v1/guardian-access/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDocumento\":\"CEDULA_CIUDADANIA\",\"numeroDocumento\":\"123\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(
                        "Si el documento corresponde a un estudiante con un acudiente autorizado, "
                                + "enviaremos un código de verificación al contacto registrado."));

        verify(guardianAccessService).requestOtp(any(), anyString());
    }

    @Test
    void anInvalidRequestPayloadIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/guardian-access/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numeroDocumento\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.path").value("/api/v1/guardian-access/request"));
    }

    @Test
    void theVerificationReturnsTheSession() throws Exception {
        when(guardianAccessService.verifyOtp(any(), anyString(), anyString()))
                .thenReturn(new SessionToken("a.b.c", Instant.parse("2026-05-20T10:00:00Z")));

        mockMvc.perform(post("/api/v1/guardian-access/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDocumento\":\"CEDULA_CIUDADANIA\",\"numeroDocumento\":\"123\","
                                + "\"codigo\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("a.b.c"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.scope").value("GUARDIAN_READONLY"));
    }

    @Test
    void anInvalidCodeIsRenderedWithTheErrorContract() throws Exception {
        when(guardianAccessService.verifyOtp(any(), anyString(), anyString()))
                .thenThrow(new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_OTP", "The verification code is not valid."));

        mockMvc.perform(post("/api/v1/guardian-access/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDocumento\":\"CEDULA_CIUDADANIA\",\"numeroDocumento\":\"123\","
                                + "\"codigo\":\"123456\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("INVALID_OTP"))
                .andExpect(jsonPath("$.path").value("/api/v1/guardian-access/verify"));
    }

    @Test
    void aLockedChallengeIsRenderedWithTheErrorContract() throws Exception {
        when(guardianAccessService.verifyOtp(any(), anyString(), anyString()))
                .thenThrow(new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS", "Too many attempts."));

        mockMvc.perform(post("/api/v1/guardian-access/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDocumento\":\"CEDULA_CIUDADANIA\",\"numeroDocumento\":\"123\","
                                + "\"codigo\":\"123456\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("TOO_MANY_ATTEMPTS"));
    }

}
