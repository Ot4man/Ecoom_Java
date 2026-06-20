package com.ekoome.authorization.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.Set;
import java.util.UUID;

public record AssignPermissionsRequest(

        @NotNull(message = "Permission IDs are required")
        Set<@NotNull UUID> permissionIds

) {
}