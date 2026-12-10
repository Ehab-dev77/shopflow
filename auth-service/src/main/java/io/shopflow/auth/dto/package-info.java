/**
 * Request and response payloads. These are intentionally separate from the JPA entities so that
 * a change to the database schema cannot silently change the public API, and so a password hash
 * can never be serialised into a response by accident.
 */
package io.shopflow.auth.dto;
