package com.stockflow.users;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param password new password, or null to keep the current one */
public record UpdateUserRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull Role role,
        @NotNull Boolean active,
        @Size(min = 12, max = 64) String password) {

    @Override
    public String toString() {
        return "UpdateUserRequest[role=" + role + ", active=" + active + "]";
    }
}
