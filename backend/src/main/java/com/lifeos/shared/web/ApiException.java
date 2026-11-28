package com.lifeos.shared.web;

import org.springframework.http.HttpStatus;

/**
 * Domain or API exception carrying an explicit HTTP status and user-safe message.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
