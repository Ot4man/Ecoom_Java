package com.ekoome.authorization.service;

import com.ekoome.authorization.repository.MemberRoleRepository;
import com.ekoome.authorization.repository.RolePermissionRepository;
import com.ekoome.common.exception.AccessDeniedException;
import com.ekoome.identity.entity.User;
import com.ekoome.identity.enums.UserStatus;
import com.ekoome.organization.entity.Organization;
import com.ekoome.organization.entity.OrganizationMember;
import com.ekoome.organization.enums.MembershipStatus;
import com.ekoome.organization.enums.OrganizationStatus;
import com.ekoome.organization.repository.OrganizationMemberRepository;
import com.ekoome.organization.repository.OrganizationRepository;

import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthorizationServiceTest {

    private final UUID actor = UUID.randomUUID();
    private final UUID tenant = UUID.randomUUID();
    private final OrganizationMemberRepository members = mock(OrganizationMemberRepository.class);
    private final RolePermissionRepository permissions = mock(RolePermissionRepository.class);
    private final AuthorizationService service = new AuthorizationService(
            members, mock(MemberRoleRepository.class), permissions, mock(OrganizationRepository.class));

    @Test
    void checksTheUnionOfScopedPermissionsAndDeniesMissingPermissions() {
        when(permissions.findEffectiveCodes(actor, tenant)).thenReturn(Set.of("ROLE_READ", "MEMBER_READ"));

        assertEquals(Set.of("ROLE_READ", "MEMBER_READ"), service.getEffectivePermissions(actor, tenant));
        assertDoesNotThrow(() -> service.requirePermission(actor, tenant, "MEMBER_READ"));
        assertThrows(AccessDeniedException.class, () -> service.requirePermission(actor, tenant, "ROLE_ASSIGN"));
        assertFalse(service.hasPermission(actor, UUID.randomUUID(), "ROLE_READ"));
        assertFalse(service.hasPermission(null, tenant, "ROLE_READ"));
    }

    @Test
    void activeMembershipRequiresActiveMemberAccountAndOrganization() {
        assertFalse(service.hasActiveMembership(actor, tenant));
        var member = new OrganizationMember();
        var user = new User();
        user.setStatus(UserStatus.ACTIVE);
        var organization = new Organization();
        member.setUser(user);
        member.setOrganization(organization);
        when(members.findByUser_IdAndOrganization_Id(actor, tenant)).thenReturn(Optional.of(member));

        assertFalse(service.hasActiveMembership(actor, tenant));
        member.setStatus(MembershipStatus.SUSPENDED);
        assertFalse(service.hasActiveMembership(actor, tenant));
        member.setStatus(MembershipStatus.ACTIVE);
        assertTrue(service.hasActiveMembership(actor, tenant));
        user.setStatus(UserStatus.INACTIVE);
        assertFalse(service.hasActiveMembership(actor, tenant));
        user.setStatus(UserStatus.ACTIVE);
        organization.setStatus(OrganizationStatus.SUSPENDED);
        assertFalse(service.hasActiveMembership(actor, tenant));
    }
}
