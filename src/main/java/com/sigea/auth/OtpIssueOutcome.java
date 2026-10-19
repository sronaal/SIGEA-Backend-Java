package com.sigea.auth;

/**
 * Result of an OTP issuance attempt.
 */
public enum OtpIssueOutcome {

    /** A new code was generated, stored and handed to the mail transport. */
    ISSUED,

    /**
     * The request arrived inside the resend cooldown: no new code is generated and the previous
     * one stays valid. The response of the portal is the same constant 202, so the cooldown never
     * reveals whether the document exists.
     */
    SUPPRESSED_BY_COOLDOWN,

    /** The mail transport failed; the challenge was discarded so a new request can be retried. */
    DELIVERY_FAILED

}
