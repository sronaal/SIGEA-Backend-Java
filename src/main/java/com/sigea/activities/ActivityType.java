package com.sigea.activities;

/**
 * Pedagogical context of an activity (authoritative spec: {@code actividades.tipo}).
 *
 * <p>Distinguishes the delivery context, not the complexity:</p>
 *
 * <ul>
 *   <li>{@link #TAREA} — work assigned for home (outside class time).</li>
 *   <li>{@link #ACTIVIDAD} — work performed during the class session.</li>
 * </ul>
 *
 * <p>Both types share the same delivery flow, file board, and grading rules. The field
 * only classifies and filters.</p>
 */
public enum ActivityType {
    /** Homework assigned outside class time. */
    TAREA,
    /** In-class activity performed during the session. */
    ACTIVIDAD,
    /** Workshop-style activity (extensible). */
    TALLER,
    /** Project-style activity (extensible). */
    PROYECTO
}