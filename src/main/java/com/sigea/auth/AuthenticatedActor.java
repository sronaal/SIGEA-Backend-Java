package com.sigea.auth;

import org.springframework.security.oauth2.jwt.Jwt;

import com.sigea.auth.service.JwtTokenService;

/**
 * The actor of a request, resolved from the validated token and never from an identifier sent by
 * the client: the account id ({@code sub}), the scope of the role and, for a student, the linked
 * student ({@code sid}).
 */
public record AuthenticatedActor(Long usuarioId, String scope, Long estudianteId) {

    public static AuthenticatedActor from(Jwt jwt) {
        String subject = jwt.getSubject();
        Long usuarioId = subject == null || subject.isBlank() ? null : Long.valueOf(subject);
        Object scope = jwt.getClaim("scope");
        Object studentId = jwt.getClaim(JwtTokenService.STUDENT_ID_CLAIM);
        return new AuthenticatedActor(usuarioId,
                scope == null ? null : String.valueOf(scope),
                studentId == null ? null : Long.valueOf(String.valueOf(studentId)));
    }
}
