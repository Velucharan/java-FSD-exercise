package com.ridehailing.exception;

/**
 * Base checked exception for domain/business outcomes that callers must handle.
 */
public class RideHailingException extends Exception {

    public RideHailingException(String message) {
        super(message);
    }

    public RideHailingException(String message, Throwable cause) {
        super(message, cause);
    }
}
