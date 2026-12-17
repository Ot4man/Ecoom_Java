package com.ekoome.organization.service;

import com.ekoome.authorization.entity.MemberRole;
import com.ekoome.authorization.repository.MemberRoleRepository;
import com.ekoome.authorization.repository.RolePermissionRepository;
import com.ekoome.authorization.service.AuthorizationService;
import com.ekoome.authorization.service.RoleService;
import com.ekoome.common.exception.AccessDeniedException;
import com.ekoome.common.exception.BusinessException;
import com.ekoome.common.exception.ConflictException;
import com.ekoome.common.exception.ResourceNotFoundException;
import com.ekoome.identity.enums.UserStatus;
import com.ekoome.identity.service.UserService;
import com.ekoome.organization.dto.request.InviteMemberRequest;
import com.ekoome.organization.dto.response.OrganizationMemberResponse;
import com.ekoome.organization.entity.OrganizationMember;
import com.ekoome.organization.enums.MembershipStatus;
import com.ekoome.organization.mapper.OrganizationMemberMapper;
import com.ekoome.organization.repository.OrganizationMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.ekoome.authorization.service.PermissionCode.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrganizationMemberService {

    private final OrganizationMemberRepository members;
    private final MemberRoleRepository assignments;
    private final RolePermissionRepository rolePermissions;
    private final UserService users;
    private final RoleService roles;
    private final AuthorizationService authorization;
    private final OrganizationMemberMapper mapper;

    @Transactional
    public OrganizationMemberResponse inviteMember(UUID actorId, UUID organizationId, InviteMemberRequest request) {
        var organization = authorization.lockOrganization(organizationId);
        authorization.requirePermission(actorId, organizationId, MEMBER_INVITE);
        var user = users.findByEmail(request.email());
        if (members.existsByUser_IdAndOrganization_Id(user.getId(), organizationId)) {
            throw new ConflictException("User already has a membership in this organization");
        }
        var invitedRoles = roles.requireDelegableRoles(actorId, organizationId, request.roleIds());

        var member = new OrganizationMember();
        member.setUser(user);
        member.setOrganization(organization);
        members.save(member);

        assignments.saveAllAndFlush(invitedRoles.stream().map(role -> {
            var assignment = new MemberRole();
            assignment.setMember(member);
            assignment.setRole(role);
            assignment.setOrganization(organization);
            return assignment;
        }).toList());
        return mapper.toResponse(member, invitedRoles.stream().map(role -> role.getId())
                .collect(Collectors.toUnmodifiableSet()));
    }

    public OrganizationMemberResponse getMember(UUID actorId, UUID organizationId, UUID membershipId) {
        authorization.requirePermission(actorId, organizationId, MEMBER_READ);
        return mapper.toResponse(findMember(organizationId, membershipId), assignedIds(organizationId, membershipId));
    }

    public List<OrganizationMemberResponse> listMembers(UUID actorId, UUID organizationId) {
        authorization.requirePermission(actorId, organizationId, MEMBER_READ);
        var roleIdsByMember = assignments.findAllByOrganization_Id(organizationId).stream()
                .collect(Collectors.groupingBy(link -> link.getMember().getId(), Collectors.mapping(
                        link -> link.getRole().getId(), Collectors.toSet())));
        return members.findAllByOrganization_Id(organizationId).stream()
                .map(member -> mapper.toResponse(member, roleIdsByMember.getOrDefault(member.getId(), Set.of())))
                .toList();
    }

    @Transactional
    public OrganizationMemberResponse acceptInvitation(UUID actorId, UUID organizationId, UUID membershipId) {
        authorization.lockOrganization(organizationId);
        var member = members.findByUser_IdAndOrganization_Id(actorId, organizationId)
                .filter(invitation -> invitation.getId().equals(membershipId))
                .orElseThrow(AccessDeniedException::new);
        requireActiveAccount(member);
        if (member.getStatus() != MembershipStatus.INVITED) {
            throw new BusinessException("Membership does not have a pending invitation");
        }
        member.setStatus(MembershipStatus.ACTIVE);
        member.setJoinedAt(Instant.now());
        members.flush();
        return mapper.toResponse(member, assignedIds(organizationId, membershipId));
    }

    @Transactional
    public OrganizationMemberResponse suspendMember(UUID actorId, UUID organizationId, UUID membershipId) {
        authorization.lockOrganization(organizationId);
        authorization.requirePermission(actorId, organizationId, MEMBER_MANAGE);
        var member = findMember(organizationId, membershipId);
        Set<UUID> roleIds = requireManageableMembership(actorId, organizationId, membershipId);
        if (member.getStatus() != MembershipStatus.ACTIVE) {
            throw new BusinessException("Only active memberships can be suspended");
        }
        member.setStatus(MembershipStatus.SUSPENDED);
        members.flush();
        return mapper.toResponse(member, roleIds);
    }

    @Transactional
    public OrganizationMemberResponse reactivateMember(UUID actorId, UUID organizationId, UUID membershipId) {
        authorization.lockOrganization(organizationId);
        authorization.requirePermission(actorId, organizationId, MEMBER_MANAGE);
        var member = findMember(organizationId, membershipId);
        Set<UUID> roleIds = requireManageableMembership(actorId, organizationId, membershipId);
        requireActiveAccount(member);
        if (member.getJoinedAt() == null || (member.getStatus() != MembershipStatus.SUSPENDED
                && member.getStatus() != MembershipStatus.INACTIVE)) {
            throw new BusinessException("Only previously joined suspended or inactive memberships can be reactivated");
        }
        member.setStatus(MembershipStatus.ACTIVE);
        members.flush();
        return mapper.toResponse(member, roleIds);
    }

    public Set<UUID> getAssignedRoleIds(UUID actorId, UUID organizationId, UUID membershipId) {
        authorization.requirePermission(actorId, organizationId, MEMBER_READ);
        findMember(organizationId, membershipId);
        return assignedIds(organizationId, membershipId);
    }

    private OrganizationMember findMember(UUID organizationId, UUID membershipId) {
        return members.findByIdAndOrganization_Id(membershipId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Membership not found"));
    }

    private Set<UUID> assignedIds(UUID organizationId, UUID membershipId) {
        return assignments.findAllByMember_IdAndOrganization_Id(membershipId, organizationId).stream()
                .map(link -> link.getRole().getId()).collect(Collectors.toUnmodifiableSet());
    }

    private Set<UUID> requireManageableMembership(UUID actorId, UUID organizationId, UUID membershipId) {
        var links = assignments.findAllByMember_IdAndOrganization_Id(membershipId, organizationId);
        if (links.stream().anyMatch(link -> AuthorizationService.isOwnerRole(link.getRole().getName()))) {
            throw new AccessDeniedException();
        }
        var roleIds = links.stream().map(link -> link.getRole().getId()).collect(Collectors.toUnmodifiableSet());
        if (!roleIds.isEmpty()) {
            var effective = authorization.getEffectivePermissions(actorId, organizationId);
            if (rolePermissions.findAllByRole_IdInAndRole_Organization_Id(roleIds, organizationId).stream()
                    .anyMatch(link -> !effective.contains(link.getPermission().getCode()))) {
                throw new AccessDeniedException();
            }
        }
        return roleIds;
    }

    private void requireActiveAccount(OrganizationMember member) {
        if (member.getUser().getStatus() != UserStatus.ACTIVE) {
            throw new AccessDeniedException();
        }
    }
}
