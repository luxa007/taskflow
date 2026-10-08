package com.taskflow.shared.security;

/**
 * The authenticated caller, built from the JWT by JwtAuthFilter and placed in the
 * SecurityContext as the principal. Controllers receive it with
 * {@code @AuthenticationPrincipal AuthenticatedUser user}; modules never parse tokens.
 */
public record AuthenticatedUser(Long userId, String email, String role) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
