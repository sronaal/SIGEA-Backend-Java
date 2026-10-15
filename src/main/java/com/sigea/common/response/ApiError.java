package com.sigea.common.response;

import java.time.Instant;

/** Canonical error payload (Req 7): {timestamp, status, error, message, path}. */
public record ApiError(Instant timestamp, int status, String error, String message, String path) {
}
