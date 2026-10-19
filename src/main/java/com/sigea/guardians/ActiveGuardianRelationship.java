package com.sigea.guardians;

/**
 * The active relationship resolved for a student document: which student and guardian the OTP
 * flow is acting for, and the PII contact where the code is delivered (redacted by toString()).
 */
public record ActiveGuardianRelationship(Long studentId, Long guardianId, String contactEmail) {

    @Override
    public String toString() {
        return "ActiveGuardianRelationship[studentId=" + studentId + ", guardianId=" + guardianId
                + ", contactEmail=<redacted>]";
    }
}
