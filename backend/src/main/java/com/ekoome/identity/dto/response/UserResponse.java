package com.ekoome.identity.dto.response;

import com.ekoome.identity.enums.UserStatus;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(

        UUID id,
        String firstName,
        String lastName,
        String email,
        String phone,
        String avatarUrl,
        UserStatus status,
        boolean emailVerified,
        Instant createdAt,
        Instant updatedAt

) {
}