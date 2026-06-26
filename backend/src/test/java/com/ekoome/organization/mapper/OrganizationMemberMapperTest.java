package com.ekoome.organization.mapper;

import com.ekoome.identity.entity.User;
import com.ekoome.organization.dto.response.OrganizationMemberResponse;
import com.ekoome.organization.entity.Organization;
import com.ekoome.organization.entity.OrganizationMember;
import com.ekoome.organization.enums.MembershipStatus;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrganizationMemberMapperTest {

    private final OrganizationMemberMapper mapper = new OrganizationMemberMapper();

    @Test
    void mapsMemberProfileAndSnapshotsAssignedRoles() {
        UUID memberId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        Instant created = Instant.parse("2026-01-01T00:00:00Z");
        Instant joined = created.plusSeconds(1);
        Instant updated = joined.plusSeconds(1);
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setFirstName("Ada");
        user.setLastName("Lovelace");
        user.setEmail("ada@example.test");
        user.setPasswordHash("test-only-hash");
        Organization organization = new Organization();
        ReflectionTestUtils.setField(organization, "id", organizationId);
        OrganizationMember member = new OrganizationMember();
        ReflectionTestUtils.setField(member, "id", memberId);
        ReflectionTestUtils.setField(member, "createdAt", created);
        ReflectionTestUtils.setField(member, "updatedAt", updated);
        member.setUser(user);
        member.setOrganization(organization);
        member.setJoinedAt(joined);
        member.setStatus(MembershipStatus.ACTIVE);
        Set<UUID> roles = new HashSet<>(Set.of(roleId));

        OrganizationMemberResponse response = mapper.toResponse(member, roles);
        roles.clear();

        assertEquals(new OrganizationMemberResponse(memberId, userId, organizationId,
                "Ada", "Lovelace", "ada@example.test", MembershipStatus.ACTIVE,
                Set.of(roleId), joined, created, updated), response);
        assertFalse(response.toString().contains("test-only-hash"));
        assertThrows(UnsupportedOperationException.class, () -> response.roleIds().remove(roleId));
        assertTrue(mapper.toResponse(member, Set.of()).roleIds().isEmpty());
    }
}
