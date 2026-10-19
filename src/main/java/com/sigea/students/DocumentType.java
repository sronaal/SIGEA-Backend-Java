package com.sigea.students;

/**
 * Student identity document types offered by the guardian-access portal (prototype options),
 * persisted as its name in a {@code VARCHAR(20)} column via {@code EnumType.STRING}.
 */
public enum DocumentType {
    TARJETA_IDENTIDAD,
    REGISTRO_CIVIL,
    CEDULA_CIUDADANIA
}
