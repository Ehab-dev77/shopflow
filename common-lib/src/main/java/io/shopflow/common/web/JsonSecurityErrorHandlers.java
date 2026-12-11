package io.shopflow.common.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.shopflow.common.error.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

/**
 * Security failures that happen inside the filter chain never reach {@code @RestControllerAdvice},
 * so without these handlers Spring Security answers with an empty body — and, with no entry point
 * configured, with 403 even for a request that carried no credentials at all.
 *
 * <p>These two handlers restore the distinction clients need: 401 means "you are not
 * authenticated", 403 means "you are, but you may not do this", both in the shared
 * {@link ApiError} shape.
 */
public final class JsonSecurityErrorHandlers {

    private JsonSecurityErrorHandlers() {
    }

    /** Returns 401 for a request that arrived without a usable identity. */
    public static AuthenticationEntryPoint unauthorizedEntryPoint(ObjectMapper objectMapper) {
        return (request, response, authException) -> write(
                objectMapper,
                request,
                response,
                HttpStatus.UNAUTHORIZED,
                "UNAUTHENTICATED",
                "Authentication is required to access this resource");
    }

    /** Returns 403 for an authenticated caller who lacks the required role. */
    public static AccessDeniedHandler forbiddenHandler(ObjectMapper objectMapper) {
        return (request, response, accessDeniedException) -> write(
                objectMapper,
                request,
                response,
                HttpStatus.FORBIDDEN,
                "ACCESS_DENIED",
                "Your account does not have permission to perform this action");
    }

    private static void write(ObjectMapper objectMapper,
                              HttpServletRequest request,
                              HttpServletResponse response,
                              HttpStatus status,
                              String code,
                              String message) throws IOException {

        ApiError error = ApiError.of(status.value(), code, message, request.getRequestURI());

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), error);
    }
}
