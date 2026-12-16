package com.ekoome.organization.dto.response;

import com.ekoome.organization.enums.OrganizationStatus;

import java.time.Instant;
import java.util.UUID;

public record OrganizationResponse(

        UUID id,
        String name,
        String slug,
        String description,
        String email,
        String phone,
        String address,
        String logoUrl,
        OrganizationStatus status,
        Instant createdAt,
        Instant updatedAt

) {
}