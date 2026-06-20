package com.ekoome.authorization.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignRoleRequest(

        @NotNull(message = "Role ID is required")
        UUID roleId

) {
}