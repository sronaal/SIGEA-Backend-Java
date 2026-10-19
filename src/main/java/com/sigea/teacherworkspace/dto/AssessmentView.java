package com.sigea.teacherworkspace.dto;

/**
 * An assessment as the professor sees it: the name, the weight as a percentage, the period and
 * whether it still counts towards the average. The field names are part of the public API.
 */
public record AssessmentView(Long id, String name, int weight, Integer period, boolean active) {
}
