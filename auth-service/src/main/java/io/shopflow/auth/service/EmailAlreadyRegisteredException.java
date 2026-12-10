package io.shopflow.auth.service;

/** Raised when a registration uses an email address that already exists. */
public class EmailAlreadyRegisteredException extends RuntimeException {

    public EmailAlreadyRegisteredException(String email) {
        super("An account already exists for " + email);
    }
}
