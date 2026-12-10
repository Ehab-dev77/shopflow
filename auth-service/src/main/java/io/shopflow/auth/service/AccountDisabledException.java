package io.shopflow.auth.service;

/** Raised when valid credentials belong to an account that has been disabled. */
public class AccountDisabledException extends RuntimeException {

    public AccountDisabledException() {
        super("This account has been disabled");
    }
}
