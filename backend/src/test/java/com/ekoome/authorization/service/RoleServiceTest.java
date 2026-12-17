package com.ekoome.authorization.service;

import com.ekoome.authorization.dto.request.AssignPermissionsRequest;
import com.ekoome.authorization.dto.request.AssignRoleRequest;
import com.ekoome.authorization.dto.request.CreateRoleRequest;
import com.ekoome.authorization.dto.request.UpdateRoleRequest;
import com.ekoome.authorization.entity.Permission;
import com.ekoome.authorization.entity.Role;
import com.ekoome.authorization.entity.RolePermission;
import com.ekoome.authorization.mapper.PermissionMapper;
import com.ekoome.authorization.mapper.RoleMapper;
import com.ekoome.authorization.repository.MemberRoleRepository;
import com.ekoome.authorization.repository.RolePermissionRepository;
import com.ekoome.authorization.repository.RoleRepository;
import com.ekoome.common.exception.AccessDeniedException;
import com.ekoome.common.exception.ConflictException;
import com.ekoome.common.exception.ResourceNotFoundException;
import com.ekoome.organization.entity.Organization;
import com.ekoome.organization.entity.OrganizationMember;
import com.ekoome.organization.enums.MembershipStatus;
import com.ekoome.organization.repository.OrganizationMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoleServiceTest {

    private final UUID actor = UUID.randomUUID();
    private final UUID tenant = UUID.randomUUID();
    private final UUID roleId = UUID.randomUUID();
    private final UUID memberId = UUID.randomUUID();
    private final RoleRepository roles = mock(RoleRepository.class);
    private final RolePermissionRepository links = mock(RolePermissionRepository.class);
    private final MemberRoleRepository assignments = mock(MemberRoleRepository.class);
    private final OrganizationMemberRepository members = mock(OrganizationMemberRepository.class);
    private final PermissionService permissions = mock(PermissionService.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final RoleService service = new RoleService(roles, links, assignments, members, permissions,
            authorization, new RoleMapper(), new PermissionMapper());
    private final Organization organization = new Organization();
    private final Role role = new Role();

    @BeforeEach
    void prepareTenant() {
        ReflectionTestUtils.setField(organization, "id", tenant);
        ReflectionTestUtils.setField(role, "id", roleId);
        role.setOrganization(organization);
        role.setName("Reader");
        when(authorization.lockOrganization(tenant)).thenReturn(organization);
        when(roles.findByIdAndOrganization_Id(roleId, tenant)).thenReturn(Optional.of(role));
    }

    @Test
    void createsAndUpdatesOrdinaryRolesAndRejectsDuplicateNames() {
        when(roles.saveAndFlush(any(Role.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals("Editor", service.createRole(actor, tenant, new CreateRoleRequest(" Editor ", null)).name());
        assertEquals("Author", service.updateRole(actor, tenant, roleId, new UpdateRoleRequest("Author", "Write")).name());
        assertSame(organization, role.getOrganization());

        when(roles.existsByNameAndOrganization_Id("Editor", tenant)).thenReturn(true);
        assertThrows(ConflictException.class,
                () -> service.createRole(actor, tenant, new CreateRoleRequest("Editor", null)));
    }

    @Test
    void rejectsForeignRolesAndDuplicateAssignments() {
        when(authorization.getEffectivePermissions(actor, tenant)).thenReturn(Set.of("ROLE_ASSIGN"));
        var request = new AssignRoleRequest(roleId);
        assertThrows(ResourceNotFoundException.class, () -> service.assignRole(actor, tenant, memberId, request));

        var member = new OrganizationMember();
        member.setStatus(MembershipStatus.ACTIVE);
        when(members.findByIdAndOrganization_Id(memberId, tenant)).thenReturn(Optional.of(member));
        when(roles.findAllByIdInAndOrganization_Id(Set.of(roleId), tenant)).thenReturn(List.of(role));
        when(assignments.existsByMember_IdAndRole_IdAndOrganization_Id(memberId, roleId, tenant)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.assignRole(actor, tenant, memberId, request));
        verify(assignments, never()).save(any());
    }

    @Test
    void replacesPermissionsByDifferenceAndSupportsEmptySets() {
        var permission = new Permission();
        UUID permissionId = UUID.randomUUID();
        ReflectionTestUtils.setField(permission, "id", permissionId);
        permission.setCode("MEMBER_READ");
        var request = new AssignPermissionsRequest(Set.of(permissionId));
        when(permissions.resolvePermissions(request.permissionIds())).thenReturn(List.of(permission));
        when(authorization.getEffectivePermissions(actor, tenant)).thenReturn(Set.of("PERMISSION_ASSIGN", "MEMBER_READ"));

        assertEquals("MEMBER_READ", service.replacePermissions(actor, tenant, roleId, request)
                .permissions().iterator().next().code());
        verify(links).saveAll(argThat(entries -> entries.iterator().next().getPermission() == permission));

        var existing = new RolePermission();
        existing.setRole(role);
        existing.setPermission(permission);
        when(links.findAllByRole_IdAndRole_Organization_Id(roleId, tenant)).thenReturn(List.of(existing));

        assertTrue(service.replacePermissions(actor, tenant, roleId, new AssignPermissionsRequest(Set.of()))
                .permissions().isEmpty());
        verify(links).deleteAll(List.of(existing));
    }

    @Test
    void blocksDelegationAndReplacementBeyondActorPermissions() {
        var permission = new Permission();
        permission.setCode("ORGANIZATION_UPDATE");
        UUID permissionId = UUID.randomUUID();
        var request = new AssignPermissionsRequest(Set.of(permissionId));
        when(permissions.resolvePermissions(request.permissionIds())).thenReturn(List.of(permission));
        when(authorization.getEffectivePermissions(actor, tenant)).thenReturn(Set.of("ROLE_ASSIGN", "PERMISSION_ASSIGN"));
        when(roles.findAllByIdInAndOrganization_Id(Set.of(roleId), tenant)).thenReturn(List.of(role));
        var link = new RolePermission();
        link.setPermission(permission);
        when(links.findAllByRole_IdInAndRole_Organization_Id(Set.of(roleId), tenant)).thenReturn(List.of(link));

        assertThrows(AccessDeniedException.class, () -> service.replacePermissions(actor, tenant, roleId, request));
        assertThrows(AccessDeniedException.class, () -> service.requireDelegableRoles(actor, tenant, Set.of(roleId)));
        assertThrows(AccessDeniedException.class, () -> service.removeRole(actor, tenant, memberId, roleId));
        verify(links, never()).saveAll(any());
    }

    @Test
    void preventsOwnerImpersonationModificationAndDeletion() {
        role.setName("OWNER");

        assertThrows(AccessDeniedException.class,
                () -> service.createRole(actor, tenant, new CreateRoleRequest(" oWnEr ", null)));
        assertThrows(AccessDeniedException.class,
                () -> service.updateRole(actor, tenant, roleId, new UpdateRoleRequest("Reader", null)));
        assertThrows(AccessDeniedException.class, () -> service.deleteRole(actor, tenant, roleId));
        verify(roles, never()).delete(any());
    }
}
