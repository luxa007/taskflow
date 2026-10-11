package com.taskflow.shared.errors;

/** Credentials are missing or wrong (HTTP 401). Messages must stay generic: never reveal which part failed. */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
