package io.shopflow.auth.domain;

/**
 * Coarse-grained authorities. Kept deliberately small: anything finer belongs in the service
 * that owns the resource, not in the token.
 */
public enum Role {

    /** Can browse products and place orders on their own behalf. */
    CUSTOMER,

    /** Can create and update the product catalogue and read every order. */
    ADMIN;

    /** @return the Spring Security authority name, e.g. {@code ROLE_ADMIN}. */
    public String authority() {
        return "ROLE_" + name();
    }
}
