package com.sigea.auth;

/**
 * Result of a verification attempt against a stored challenge.
 */
public enum OtpVerificationOutcome {

    /** The code matched a live challenge: it is consumed and a session may be minted. */
    SUCCESS,

    /** Wrong, expired, unknown or already used code. Every case is indistinguishable. */
    INVALID,

    /** The challenge reached the maximum number of failed attempts and is locked. */
    LOCKED

}
