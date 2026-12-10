package io.shopflow.auth.service;

/**
 * Raised for both an unknown email and a wrong password. The two cases are deliberately
 * indistinguishable to the caller, so the endpoint cannot be used to enumerate accounts.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Email or password is incorrect");
    }
}
