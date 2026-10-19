package com.sigea.auth;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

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

    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final Duration expiration;

    public JwtTokenService(JwtEncoder jwtEncoder,
            @Value("${sigea.jwt.issuer:sigea}") String issuer,
            @Value("${sigea.jwt.expiration-ms:900000}") long expirationMs) {
        this.jwtEncoder = jwtEncoder;
        this.issuer = issuer;
        this.expiration = Duration.ofMillis(expirationMs);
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

}
