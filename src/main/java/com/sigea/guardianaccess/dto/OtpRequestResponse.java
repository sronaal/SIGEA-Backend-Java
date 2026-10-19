package com.sigea.guardianaccess.dto;

/**
 * Body of {@code POST /api/v1/guardian-access/request}. The message is constant: it is the same
 * for a known document, an unknown document, a student without a relationship and a request
 * inside the resend cooldown, so the response never reveals whether the document exists.
 */
public record OtpRequestResponse(String message) {

    public static final String GENERIC_MESSAGE = "Si el documento corresponde a un estudiante con un "
            + "acudiente autorizado, enviaremos un código de verificación al contacto registrado.";

    public static OtpRequestResponse generic() {
        return new OtpRequestResponse(GENERIC_MESSAGE);
    }

}
