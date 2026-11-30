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
import com.sigea.auth.dto.SessionIdentity;
import com.sigea.auth.service.PasswordAuthService;

/**
 * Public surface of the application access: the credential login and the identity of the
 * session. The login is the only new public route; there is no logout endpoint and no refresh
 * token.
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

    /** Returns the identity of the session, always the one of the validated token. */
    @GetMapping("/me")
    public ResponseEntity<SessionIdentity> me(@AuthenticationPrincipal Jwt jwt) {
        Instant expiresAt = jwt.getExpiresAt();
        return ResponseEntity.ok(passwordAuthService.identity(AuthenticatedActor.from(jwt), expiresAt));
    }

}
