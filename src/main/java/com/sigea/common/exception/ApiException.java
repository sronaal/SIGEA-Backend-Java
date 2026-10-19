package com.sigea.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Application failure with an explicit HTTP status and error code, rendered with the central
 * {@link com.sigea.common.response.ApiError} contract. It carries the failures the framework
 * cannot express on its own (an invalid OTP, a locked challenge, a revoked relationship).
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public ApiException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }

}
