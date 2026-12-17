package com.ekoome.organization.service;

import com.ekoome.authorization.entity.MemberRole;
import com.ekoome.authorization.entity.Role;
import com.ekoome.authorization.repository.MemberRoleRepository;
import com.ekoome.authorization.repository.RolePermissionRepository;
import com.ekoome.authorization.service.AuthorizationService;
import com.ekoome.authorization.service.RoleService;
import com.ekoome.common.exception.AccessDeniedException;
import com.ekoome.common.exception.ConflictException;
import com.ekoome.common.exception.ResourceNotFoundException;
import com.ekoome.identity.entity.User;
import com.ekoome.identity.enums.UserStatus;
import com.ekoome.identity.service.UserService;
import com.ekoome.organization.dto.request.InviteMemberRequest;
import com.ekoome.organization.entity.Organization;
import com.ekoome.organization.entity.OrganizationMember;
import com.ekoome.organization.enums.MembershipStatus;
import com.ekoome.organization.mapper.OrganizationMemberMapper;
import com.ekoome.organization.repository.OrganizationMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrganizationMemberServiceTest {

    private final UUID actor = UUID.randomUUID();
    private final UUID tenant = UUID.randomUUID();
    private final UUID roleId = UUID.randomUUID();
    private final UUID memberId = UUID.randomUUID();
    private final UUID inviteeId = UUID.randomUUID();
    private final OrganizationMemberRepository members = mock(OrganizationMemberRepository.class);
    private final MemberRoleRepository assignments = mock(MemberRoleRepository.class);
    private final UserService users = mock(UserService.class);
    private final RoleService roles = mock(RoleService.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final OrganizationMemberService service = new OrganizationMemberService(members, assignments,
            mock(RolePermissionRepository.class), users, roles, authorization, new OrganizationMemberMapper());
    private final InviteMemberRequest request = new InviteMemberRequest("guest@example.test", Set.of(roleId));
    private final OrganizationMember member = new OrganizationMember();
    private final Role role = new Role();

    @BeforeEach
    void createFixtures() {
        var organization = new Organization();
        var user = new User();
        user.setStatus(UserStatus.ACTIVE);
        ReflectionTestUtils.setField(organization, "id", tenant);
        ReflectionTestUtils.setField(user, "id", inviteeId);
        ReflectionTestUtils.setField(role, "id", roleId);
        ReflectionTestUtils.setField(member, "id", memberId);
        member.setOrganization(organization);
        member.setUser(user);
        when(authorization.lockOrganization(tenant)).thenReturn(organization);
        when(users.findByEmail(request.email())).thenReturn(user);
    }

    @Test
    void createsInvitationWithDelegatedRole() {
        when(roles.requireDelegableRoles(actor, tenant, request.roleIds())).thenReturn(List.of(role));

        var response = service.inviteMember(actor, tenant, request);

        assertEquals(MembershipStatus.INVITED, response.status());
        assertEquals(inviteeId, response.userId());
        assertEquals(Set.of(roleId), response.roleIds());
        verify(assignments).saveAllAndFlush(argThat(links -> links.iterator().next().getRole() == role));
    }

    @Test
    void rejectsDuplicateMembershipAndCrossTenantRoleBeforeWriting() {
        when(members.existsByUser_IdAndOrganization_Id(inviteeId, tenant)).thenReturn(true, false);
        when(roles.requireDelegableRoles(actor, tenant, request.roleIds()))
                .thenThrow(new ResourceNotFoundException("Role not found"));

        assertThrows(ConflictException.class, () -> service.inviteMember(actor, tenant, request));
        assertThrows(ResourceNotFoundException.class, () -> service.inviteMember(actor, tenant, request));
        verify(members, never()).save(any());
        verifyNoInteractions(assignments);
    }

    @Test
    void onlyInviteeCanAcceptAndJoin() {
        when(members.findByUser_IdAndOrganization_Id(inviteeId, tenant)).thenReturn(Optional.of(member));

        assertThrows(AccessDeniedException.class, () -> service.acceptInvitation(actor, tenant, memberId));
        var response = service.acceptInvitation(inviteeId, tenant, memberId);
        assertEquals(MembershipStatus.ACTIVE, response.status());
        assertNotNull(response.joinedAt());
    }

    @Test
    void rejectsOwnerSuspension() {
        var assignment = new MemberRole();
        role.setName("OWNER");
        assignment.setRole(role);
        member.setStatus(MembershipStatus.ACTIVE);
        when(members.findByIdAndOrganization_Id(memberId, tenant)).thenReturn(Optional.of(member));
        when(assignments.findAllByMember_IdAndOrganization_Id(memberId, tenant)).thenReturn(List.of(assignment));

        assertThrows(AccessDeniedException.class, () -> service.suspendMember(actor, tenant, memberId));
        assertEquals(MembershipStatus.ACTIVE, member.getStatus());
    }
}
