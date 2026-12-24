package com.placeprep.exception;

import org.springframework.http.HttpStatus;

/**
 * RFC 6749 compliant exception for OAuth 2.0 token endpoint errors.
 */
public class OAuthTokenException extends RuntimeException {

    private final String error;
    private final String errorDescription;
    private final HttpStatus status;

    public OAuthTokenException(String error, String errorDescription, HttpStatus status) {
        super(errorDescription);
        this.error = error;
        this.errorDescription = errorDescription;
        this.status = status;
    }

    public String getError() {
        return error;
    }

    public String getErrorDescription() {
        return errorDescription;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
