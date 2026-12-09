package com.sigea.auth.dto;

/**
 * Identity of the account behind a session. The hash of the password never travels: the view
 * carries only what the frontend renders.
 */
public record AuthUserView(Long id, String nombres, String apellidos, String correo, String rol,
        Long estudianteId) {
}
