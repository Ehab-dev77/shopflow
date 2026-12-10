package io.shopflow.common.security;

/** Raised when an access token cannot be trusted: bad signature, wrong format or expired. */
public class InvalidTokenException extends RuntimeException {

    public InvalidTokenException(String message) {
        super(message);
    }

    public InvalidTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}
