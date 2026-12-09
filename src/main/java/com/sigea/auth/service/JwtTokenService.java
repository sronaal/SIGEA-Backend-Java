package com.sigea.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import com.sigea.auth.SessionToken;

/**
 * Mints the short-lived, read-only session token of a guardian. The claims are minimal on
 * purpose: the student id ({@code sub}), the guardian id ({@code gid}), the issuer, the issue and
 * expiration instants and the {@code GUARDIAN_READONLY} scope. No document, e-mail address, name
 * or hash ever travels inside the token, and there is no refresh token.
 */
@Service
public class JwtTokenService {

    /** The only scope a guardian session may carry. */
    public static final String GUARDIAN_SCOPE = "GUARDIAN_READONLY";

    /** Claim holding the guardian (acudiente) id the session is bound to. */
    public static final String GUARDIAN_ID_CLAIM = "gid";

    /** The scope of a student session. */
    public static final String STUDENT_SCOPE = "STUDENT";

    /** The scope of a teacher session. */
    public static final String TEACHER_SCOPE = "TEACHER";

    /** Claim holding the student id; it only travels in a student session. */
    public static final String STUDENT_ID_CLAIM = "sid";

    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final Duration expiration;
    private final Duration userExpiration;

    @Autowired
    public JwtTokenService(JwtEncoder jwtEncoder,
            @Value("${sigea.jwt.issuer:sigea}") String issuer,
            @Value("${sigea.jwt.expiration-ms:900000}") long expirationMs,
            @Value("${sigea.jwt.user-expiration-ms:3600000}") long userExpirationMs) {
        this.jwtEncoder = jwtEncoder;
        this.issuer = issuer;
        this.expiration = Duration.ofMillis(expirationMs);
        this.userExpiration = Duration.ofMillis(userExpirationMs);
    }

    /** Shortcut for the callers that only mint guardian sessions. */
    public JwtTokenService(JwtEncoder jwtEncoder, String issuer, long expirationMs) {
        this(jwtEncoder, issuer, expirationMs, 3_600_000L);
    }

    /**
     * @return a signed token for the student/guardian pair, valid for the configured short TTL
     */
    public SessionToken mint(Long estudianteId, Long acudienteId) {
        // The `iat`/`exp` claims of a JWT have second granularity, so the instants are truncated
        // here: the expiration returned to the client is exactly the `exp` carried by the token.
        Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(expiration).truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(String.valueOf(estudianteId))
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim(GUARDIAN_ID_CLAIM, acudienteId)
                .claim("scope", GUARDIAN_SCOPE)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String value = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new SessionToken(value, expiresAt);
    }

    /** The lifetime of the sessions minted by this service. */
    public Duration expiration() {
        return expiration;
    }

    /**
     * Mints the session token of the application (student or teacher). The claims are minimal on
     * purpose: the account id ({@code sub}), the issuer, the issue and expiration instants, the
     * {@code scope} of the role and, only for a student, the student id ({@code sid}). No e-mail
     * address, name, document, role in clear or hash ever travels inside the token. The token is
     * renewed through the opaque refresh token minted by {@code RefreshTokenService}, never by
     * reusing the access token.
     *
     * @param usuarioId the account the session is bound to
     * @param estudianteId the linked student, or {@code null} for a teacher
     * @param scope {@link #STUDENT_SCOPE} or {@link #TEACHER_SCOPE}
     */
    public SessionToken mintUserSession(Long usuarioId, Long estudianteId, String scope) {
        Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(userExpiration).truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(String.valueOf(usuarioId))
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("scope", scope);
        if (estudianteId != null) {
            claims.claim(STUDENT_ID_CLAIM, estudianteId);
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String value = jwtEncoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new SessionToken(value, expiresAt);
    }

    /** The lifetime of the sessions of the application minted by this service. */
    public Duration userExpiration() {
        return userExpiration;
    }

}
