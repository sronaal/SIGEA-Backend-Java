package com.sigea.submissions;

/**
 * Error codes of the delivery conflicts shared by the student portal and the attachment management,
 * so the same failure always answers with the same code.
 */
public final class SubmissionErrorCodes {

    /** The delivery is already graded, so neither its content nor its attachments may change. */
    public static final String SUBMISSION_ALREADY_GRADED = "SUBMISSION_ALREADY_GRADED";

    /** The due date of the activity has passed, so the delivery cannot be updated. */
    public static final String SUBMISSION_DEADLINE_PASSED = "SUBMISSION_DEADLINE_PASSED";

    private SubmissionErrorCodes() {
    }
}
