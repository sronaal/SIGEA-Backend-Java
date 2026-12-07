package com.sigea.guardianaccess.service;

import java.time.Instant;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.auth.service.JwtTokenService;
import com.sigea.auth.service.OtpService;
import com.sigea.auth.OtpVerificationOutcome;
import com.sigea.auth.SessionToken;
import com.sigea.common.exception.ApiException;
import com.sigea.guardianaccess.dto.GuardianProfileResponse;
import com.sigea.guardians.ActiveGuardianRelationship;
import com.sigea.guardians.service.GuardianRelationshipService;
import com.sigea.students.DocumentType;

/**
 * Orchestrates the guardian access flow: the anti-enumeration request, the verification that
 * mints the session and the read-only profile of the student bound to the validated token.
 */
@Service
public class GuardianAccessService {

    static final String INVALID_OTP = "INVALID_OTP";
    static final String TOO_MANY_ATTEMPTS = "TOO_MANY_ATTEMPTS";
    static final String ACCESS_DENIED = "ACCESS_DENIED";

    private static final String INVALID_OTP_MESSAGE = "The verification code is not valid.";
    private static final String TOO_MANY_ATTEMPTS_MESSAGE = "The verification code was used too many times. "
            + "Request a new code to continue.";
    private static final String ACCESS_DENIED_MESSAGE = "The session is not authorized for this student.";

    private final GuardianRelationshipService relationshipService;
    private final OtpService otpService;
    private final JwtTokenService tokenService;
    private final GuardianProfileService profileService;

    public GuardianAccessService(GuardianRelationshipService relationshipService, OtpService otpService,
            JwtTokenService tokenService, GuardianProfileService profileService) {
        this.relationshipService = relationshipService;
        this.otpService = otpService;
        this.tokenService = tokenService;
        this.profileService = profileService;
    }

    /**
     * Requests a one-time code. The caller always answers with the same constant 202, whether the
     * document exists, whether the student has an active relationship and whether the request is
     * inside the resend cooldown.
     *
     * <p>No transaction is opened here on purpose: the challenge and its delivery are committed by
     * the OTP service, so a failed delivery never leaves a pending code behind.
     */
    public void requestOtp(DocumentType tipoDocumento, String numeroDocumento) {
        Optional<ActiveGuardianRelationship> relationship = relationshipService
                .resolveActive(tipoDocumento, numeroDocumento);
        relationship.ifPresent(otpService::issue);
    }

    /**
     * Verifies a code and mints the read-only session. Every failure (unknown document, wrong,
     * expired or used code) answers with the same 401; a challenge with too many failed attempts
     * answers 429.
     *
     * <p>No transaction is opened here on purpose: the failed attempt is committed by the OTP
     * service before the error is raised, so the lockout survives the 401/429 answer.
     */
    public SessionToken verifyOtp(DocumentType tipoDocumento, String numeroDocumento, String codigo) {
        Optional<ActiveGuardianRelationship> relationship = relationshipService
                .resolveActive(tipoDocumento, numeroDocumento);
        if (relationship.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, INVALID_OTP, INVALID_OTP_MESSAGE);
        }
        ActiveGuardianRelationship active = relationship.orElseThrow();
        OtpVerificationOutcome outcome = otpService.verify(active, codigo);
        if (outcome == OtpVerificationOutcome.LOCKED) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, TOO_MANY_ATTEMPTS, TOO_MANY_ATTEMPTS_MESSAGE);
        }
        if (outcome != OtpVerificationOutcome.SUCCESS) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, INVALID_OTP, INVALID_OTP_MESSAGE);
        }
        return tokenService.mint(active.studentId(), active.guardianId());
    }

    /**
     * Builds the read-only profile of the student bound to the validated session. The student and
     * the guardian always come from the token, never from a client supplied identifier, and the
     * relationship is revalidated: a revoked relationship answers 403.
     */
    @Transactional(readOnly = true)
    public GuardianProfileResponse profile(Long estudianteId, Long acudienteId, Instant expiresAt) {
        if (estudianteId == null || acudienteId == null
                || !relationshipService.isActive(estudianteId, acudienteId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ACCESS_DENIED, ACCESS_DENIED_MESSAGE);
        }
        return profileService.buildProfile(estudianteId, expiresAt);
    }

}
