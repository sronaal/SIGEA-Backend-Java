package com.sigea.academic;

/**
 * The state of a weighted average (specification §8.2): {@code DEFINITIVE} only when every
 * required assessment is graded and the active weights add up to 100%, {@code PROVISIONAL} with
 * partial data and {@code UNAVAILABLE} when the metric cannot be computed.
 */
public enum AverageStatus {
    DEFINITIVE,
    PROVISIONAL,
    UNAVAILABLE
}
