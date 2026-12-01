package com.sigea.guardianaccess.controller;

import java.time.Instant;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sigea.auth.service.JwtTokenService;
import com.sigea.auth.SessionToken;
import com.sigea.guardianaccess.dto.GuardianProfileResponse;
import com.sigea.guardianaccess.dto.OtpRequestPayload;
import com.sigea.guardianaccess.dto.OtpRequestResponse;
import com.sigea.guardianaccess.dto.OtpVerifyPayload;
import com.sigea.guardianaccess.dto.OtpVerifyResponse;
import com.sigea.guardianaccess.service.GuardianAccessService;

import jakarta.validation.Valid;

/**
 * Public surface of the guardian portal: request a one-time code, verify it and read the
 * authorized academic profile. The only three routes of this capability; there is no write
 * endpoint, no logout and no refresh token.
 */
@RestController
@RequestMapping("/api/v1/guardian-access")
public class GuardianAccessController {

    private final GuardianAccessService guardianAccessService;

    public GuardianAccessController(GuardianAccessService guardianAccessService) {
        this.guardianAccessService = guardianAccessService;
    }

    /**
     * Requests a one-time code. The answer is always the same 202 with the same body, so it never
     * reveals whether the document belongs to a registered student.
     */
    @PostMapping("/request")
    public ResponseEntity<OtpRequestResponse> request(@Valid @RequestBody OtpRequestPayload payload) {
        guardianAccessService.requestOtp(payload.tipoDocumento(), payload.numeroDocumento());
        return ResponseEntity.accepted().body(OtpRequestResponse.generic());
    }

    /**
     * Verifies the code and returns the short lived read-only session. A wrong, expired or used
     * code answers 401 and a locked challenge answers 429.
     */
    @PostMapping("/verify")
    public ResponseEntity<OtpVerifyResponse> verify(@Valid @RequestBody OtpVerifyPayload payload) {
        SessionToken session = guardianAccessService.verifyOtp(payload.tipoDocumento(), payload.numeroDocumento(),
                payload.codigo());
        return ResponseEntity.ok(new OtpVerifyResponse(session.value(), OtpVerifyResponse.BEARER,
                JwtTokenService.GUARDIAN_SCOPE, session.expiresAt()));
    }

    /**
     * Returns the read-only academic profile of the student bound to the validated session. The
     * student and the guardian are read from the token; any identifier sent by the client is
     * ignored.
     */
    @GetMapping("/profile")
    public ResponseEntity<GuardianProfileResponse> profile(@AuthenticationPrincipal Jwt jwt) {
        Long estudianteId = studentIdOf(jwt);
        Long acudienteId = guardianIdOf(jwt);
        Instant expiresAt = jwt.getExpiresAt();
        return ResponseEntity.ok(guardianAccessService.profile(estudianteId, acudienteId, expiresAt));
    }

    private Long studentIdOf(Jwt jwt) {
        String subject = jwt.getSubject();
        if (subject == null || subject.isBlank()) {
            return null;
        }
        return Long.valueOf(subject);
    }

    private Long guardianIdOf(Jwt jwt) {
        Object claim = jwt.getClaim(JwtTokenService.GUARDIAN_ID_CLAIM);
        if (claim == null) {
            return null;
        }
        return Long.valueOf(String.valueOf(claim));
    }

}
