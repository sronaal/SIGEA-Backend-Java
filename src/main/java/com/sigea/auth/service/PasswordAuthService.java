package com.sigea.auth.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.auth.AuthenticatedActor;
import com.sigea.auth.SessionToken;
import com.sigea.auth.dto.AuthResponse;
import com.sigea.auth.dto.AuthUserView;
import com.sigea.auth.dto.LoginRequest;
import com.sigea.auth.dto.RefreshRequest;
import com.sigea.auth.dto.SessionIdentity;
import com.sigea.common.exception.ApiException;
import com.sigea.students.Student;
import com.sigea.users.UserAccount;
import com.sigea.users.repository.UserAccountRepository;
import com.sigea.users.UserRole;
import com.sigea.users.UserStatus;

/**
 * Credential login of the application (specification §8.1). An unknown e-mail, a wrong password and
 * an inactive account answer the very same 401, so the login never reveals whether an account
 * exists; the failed attempts are bounded by the {@link LoginAttemptService}.
 */
@Service
public class PasswordAuthService {

    static final String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    static final String LOGIN_RATE_LIMITED = "LOGIN_RATE_LIMITED";

    private static final String INVALID_CREDENTIALS_MESSAGE = "The credentials are not valid.";
    private static final String LOGIN_RATE_LIMITED_MESSAGE = "Too many failed attempts. Try again later.";

    private final UserAccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final LoginAttemptService attemptService;
    private final JwtTokenService tokenService;
    private final RefreshTokenService refreshTokenService;
    /** A hash of a random value, used to spend the same time on an unknown account. */
    private final String unknownAccountHash;

    public PasswordAuthService(UserAccountRepository accountRepository, PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy, LoginAttemptService attemptService, JwtTokenService tokenService,
            RefreshTokenService refreshTokenService) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.attemptService = attemptService;
        this.tokenService = tokenService;
        this.refreshTokenService = refreshTokenService;
        this.unknownAccountHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Verifies the credentials and mints the session of the account.
     *
     * @throws ApiException a 401 {@code INVALID_CREDENTIALS} for every rejected credential, a 429
     *         {@code LOGIN_RATE_LIMITED} when the account is blocked and a 400
     *         {@code VALIDATION_ERROR} when the password does not satisfy the policy
     */
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String correo = normalize(request.correo());
        passwordPolicy.validate(request.password());

        if (attemptService.isBlocked(correo)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, LOGIN_RATE_LIMITED,
                    LOGIN_RATE_LIMITED_MESSAGE);
        }

        Optional<UserAccount> account = accountRepository.findByCorreo(correo);
        if (account.isEmpty()) {
            passwordEncoder.matches(request.password(), unknownAccountHash);
            attemptService.recordFailure(correo);
            throw invalidCredentials();
        }

        UserAccount user = account.orElseThrow();
        if (user.getEstado() != UserStatus.ACTIVO
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            attemptService.recordFailure(correo);
            throw invalidCredentials();
        }

        attemptService.reset(correo);
        user.registerAccess(LocalDateTime.now());
        accountRepository.save(user);

        String scope = scopeOf(user.getRol());
        SessionToken session = tokenService.mintUserSession(user.getId(), studentIdOf(user), scope);
        RefreshTokenService.Issued refresh = refreshTokenService.issue(user.getId());
        return new AuthResponse(session.value(), AuthResponse.BEARER, scope, user.getRol().name(),
                session.expiresAt(), refresh.token(), refresh.expiresAt(), viewOf(user));
    }

    /**
     * Exchanges a valid refresh token for a fresh access token and a rotated refresh token. The
     * account behind the token is re-read, so an account deactivated after the login cannot keep
     * renewing its session.
     *
     * @throws ApiException a 401 {@code INVALID_REFRESH_TOKEN} when the token is unknown, revoked
     *         or expired, and the generic 401 when the account is no longer active
     */
    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        Long usuarioId = refreshTokenService.consume(request.refreshToken());
        UserAccount user = accountRepository.findById(usuarioId)
                .filter(account -> account.getEstado() == UserStatus.ACTIVO)
                .orElseThrow(this::invalidCredentials);

        String scope = scopeOf(user.getRol());
        SessionToken session = tokenService.mintUserSession(user.getId(), studentIdOf(user), scope);
        RefreshTokenService.Issued refresh = refreshTokenService.issue(user.getId());
        return new AuthResponse(session.value(), AuthResponse.BEARER, scope, user.getRol().name(),
                session.expiresAt(), refresh.token(), refresh.expiresAt(), viewOf(user));
    }

    /** Revokes the presented refresh token. Idempotent: an unknown token is not an error. */
    @Transactional
    public void logout(RefreshRequest request) {
        refreshTokenService.revoke(request.refreshToken());
    }

    /**
     * @param actor the actor resolved from the validated token
     * @param expiresAt the expiration of the validated session
     * @return the identity of the session, always the one of the token
     */
    @Transactional(readOnly = true)
    public SessionIdentity identity(AuthenticatedActor actor, Instant expiresAt) {
        UserAccount user = accountRepository.findById(actor.usuarioId())
                .filter(account -> account.getEstado() == UserStatus.ACTIVO)
                .orElseThrow(this::invalidCredentials);

        return new SessionIdentity(actor.scope(), user.getRol().name(), expiresAt, viewOf(user));
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS, INVALID_CREDENTIALS_MESSAGE);
    }

    private String normalize(String correo) {
        return correo.trim().toLowerCase(Locale.ROOT);
    }

    private String scopeOf(UserRole rol) {
        return rol == UserRole.PROFESOR ? JwtTokenService.TEACHER_SCOPE : JwtTokenService.STUDENT_SCOPE;
    }

    private Long studentIdOf(UserAccount user) {
        Student student = user.getEstudiante();
        return student == null ? null : student.getId();
    }

    private AuthUserView viewOf(UserAccount user) {
        Student student = user.getEstudiante();
        String nombres = user.getNombres() != null ? user.getNombres()
                : student == null ? null : student.getNombres();
        String apellidos = user.getApellidos() != null ? user.getApellidos()
                : student == null ? null : student.getApellidos();
        return new AuthUserView(user.getId(), nombres, apellidos, user.getCorreo(), user.getRol().name(),
                student == null ? null : student.getId());
    }

}
