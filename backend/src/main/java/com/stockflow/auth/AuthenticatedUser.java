package com.stockflow.auth;

import com.stockflow.users.Role;
import com.stockflow.users.User;

/** The signed-in user, available in controllers through {@code @AuthenticationPrincipal}. */
public record AuthenticatedUser(Long id, String name, String email, Role role) {

    static AuthenticatedUser from(User user) {
        return new AuthenticatedUser(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
