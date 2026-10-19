package com.sigea.guardians;

/**
 * The active relationship resolved for a student document: which student and guardian the OTP
 * flow is acting for, and the contact where the code is delivered.
 */
public record ActiveGuardianRelationship(Long studentId, Long guardianId, String contactEmail) {
}
