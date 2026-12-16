package com.ekoome.organization.dto.response;

import com.ekoome.organization.enums.MembershipStatus;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record OrganizationMemberResponse(

        UUID id,
        UUID userId,
        UUID organizationId,

        String firstName,
        String lastName,
        String email,

        MembershipStatus status,

        Set<UUID> roleIds,

        Instant joinedAt,
        Instant createdAt,
        Instant updatedAt

) {
}