package com.ekoome.organization.service;

import com.ekoome.authorization.entity.MemberRole;
import com.ekoome.authorization.entity.Permission;
import com.ekoome.authorization.repository.MemberRoleRepository;
import com.ekoome.authorization.repository.RolePermissionRepository;
import com.ekoome.authorization.repository.RoleRepository;
import com.ekoome.authorization.service.AuthorizationService;
import com.ekoome.authorization.service.PermissionService;
import com.ekoome.common.exception.AccessDeniedException;
import com.ekoome.common.exception.ConflictException;
import com.ekoome.identity.entity.User;
import com.ekoome.identity.service.UserService;
import com.ekoome.organization.dto.request.CreateOrganizationRequest;
import com.ekoome.organization.enums.MembershipStatus;
import com.ekoome.organization.mapper.OrganizationMapper;
import com.ekoome.organization.repository.OrganizationMemberRepository;
import com.ekoome.organization.repository.OrganizationRepository;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static com.ekoome.authorization.service.PermissionCode.ORGANIZATION_READ;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrganizationServiceTest {

    private final UUID actor = UUID.randomUUID();
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final OrganizationMemberRepository members = mock(OrganizationMemberRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final MemberRoleRepository assignments = mock(MemberRoleRepository.class);
    private final RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
    private final UserService users = mock(UserService.class);
    private final PermissionService permissions = mock(PermissionService.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final OrganizationService service = new OrganizationService(organizations, members, roles,
            assignments, rolePermissions, users, permissions, authorization, new OrganizationMapper());
    private final CreateOrganizationRequest request = new CreateOrganizationRequest(
            "Acme", " ACME ", null, null, null, null, null);

    @Test
    void bootstrapsOrganizationAndAssignsOwnerToActiveCreator() {
        User user = new User();
        when(users.requireActiveUser(actor)).thenReturn(user);
        when(permissions.getOwnerPermissions()).thenReturn(List.of(new Permission()));

        assertEquals("acme", service.createOrganization(actor, request).slug());

        var captor = ArgumentCaptor.forClass(MemberRole.class);
        verify(assignments).saveAndFlush(captor.capture());
        var assignment = captor.getValue();
        assertEquals("OWNER", assignment.getRole().getName());
        assertSame(assignment.getOrganization(), assignment.getRole().getOrganization());
        assertSame(assignment.getOrganization(), assignment.getMember().getOrganization());
        assertSame(user, assignment.getMember().getUser());
        assertEquals(MembershipStatus.ACTIVE, assignment.getMember().getStatus());
        assertNotNull(assignment.getMember().getJoinedAt());
        verify(members).save(assignment.getMember());
        verify(roles).save(assignment.getRole());
        verify(rolePermissions).saveAll(argThat(links -> links.iterator().hasNext()));
    }

    @Test
    void rejectsDuplicateSlugBeforeWriting() {
        when(organizations.existsBySlug("acme")).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.createOrganization(actor, request));
        verify(organizations, never()).saveAndFlush(any());
    }

    @Test
    void checksAuthorizationBeforeReadingOrganization() {
        UUID tenant = UUID.randomUUID();
        doThrow(new AccessDeniedException()).when(authorization).requirePermission(actor, tenant, ORGANIZATION_READ);
        assertThrows(AccessDeniedException.class, () -> service.getOrganization(actor, tenant));
        verifyNoInteractions(organizations);
    }
}
