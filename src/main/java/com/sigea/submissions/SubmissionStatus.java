package com.sigea.submissions;

/**
 * Derived state of a delivery (no column): no row means {@code PENDIENTE}, a row without grade
 * means {@code ENTREGADA} and a row with grade means {@code CALIFICADA}.
 */
public enum SubmissionStatus {
    PENDIENTE,
    ENTREGADA,
    CALIFICADA
}
