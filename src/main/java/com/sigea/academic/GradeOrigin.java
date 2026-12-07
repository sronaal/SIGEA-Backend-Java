package com.sigea.academic;

/**
 * The origin of a grade inside the unified weighted average: a formal assessment
 * ({@link #EVALUACION}) or an activity delivery ({@link #ACTIVIDAD}). Both share the same 100%
 * budget, so the average is computed over the origin-agnostic read model
 * {@link GradeItem}.
 */
public enum GradeOrigin {
    EVALUACION,
    ACTIVIDAD
}
