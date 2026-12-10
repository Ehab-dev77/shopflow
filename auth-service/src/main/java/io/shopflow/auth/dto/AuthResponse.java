package io.shopflow.auth.dto;

import java.util.List;

/**
 * @param accessToken the signed JWT to send as {@code Authorization: Bearer <token>}
 * @param expiresIn   token lifetime in seconds
 */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserSummary user
) {

    public static AuthResponse bearer(String accessToken, long expiresInSeconds, UserSummary user) {
        return new AuthResponse(accessToken, "Bearer", expiresInSeconds, user);
    }

    public record UserSummary(Long id, String email, String fullName, List<String> roles) {
    }
}
