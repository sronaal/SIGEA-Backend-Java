package com.sigea.auth.controller;

import java.time.Instant;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import com.sigea.auth.AuthenticatedActor;
import com.sigea.auth.dto.AuthResponse;
import com.sigea.auth.dto.LoginRequest;
import com.sigea.auth.dto.RefreshRequest;
import com.sigea.auth.dto.SessionIdentity;
import com.sigea.auth.service.PasswordAuthService;

/**
 * Public surface of the application access: the credential login, the rotation of the refresh
 * token, the logout and the identity of the session. The login, the refresh and the logout are
 * public: the last two are authenticated by the refresh token they carry, never by the bearer
 * access token, which may already be expired.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final PasswordAuthService passwordAuthService;

    public AuthController(PasswordAuthService passwordAuthService) {
        this.passwordAuthService = passwordAuthService;
    }

    /** Verifies the credentials and mints the session of the account. */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(passwordAuthService.login(request));
    }

    /** Exchanges a valid refresh token for a new access token and a rotated refresh token. */
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(passwordAuthService.refresh(request));
    }

    /** Revokes the refresh token so the session can no longer be renewed. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        passwordAuthService.logout(request);
        return ResponseEntity.noContent().build();
    }

    /** Returns the identity of the session, always the one of the validated token. */
    @GetMapping("/me")
    public ResponseEntity<SessionIdentity> me(@AuthenticationPrincipal Jwt jwt) {
        Instant expiresAt = jwt.getExpiresAt();
        return ResponseEntity.ok(passwordAuthService.identity(AuthenticatedActor.from(jwt), expiresAt));
    }

}
