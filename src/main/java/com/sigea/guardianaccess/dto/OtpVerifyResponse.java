package com.sigea.guardianaccess.dto;

import java.time.Instant;

/**
 * Body of the successful {@code POST /api/v1/guardian-access/verify}: the short lived bearer
 * token of the guardian session and the instant it expires. There is no refresh token.
 */
public record OtpVerifyResponse(String accessToken, String tokenType, String scope, Instant expiresAt) {

    public static final String BEARER = "Bearer";

}
