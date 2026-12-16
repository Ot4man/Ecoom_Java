package com.ekoome.authorization.dto.response;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record RoleResponse(

        UUID id,
        UUID organizationId,

        String name,
        String description,

        Set<PermissionResponse> permissions,

        Instant createdAt,
        Instant updatedAt

) {
}