package com.ekoome.authorization.service;

import com.ekoome.authorization.dto.request.AssignPermissionsRequest;
import com.ekoome.authorization.dto.request.AssignRoleRequest;
import com.ekoome.authorization.dto.request.CreateRoleRequest;
import com.ekoome.authorization.dto.request.UpdateRoleRequest;
import com.ekoome.authorization.dto.response.PermissionResponse;
import com.ekoome.authorization.dto.response.RoleResponse;
import com.ekoome.authorization.entity.MemberRole;
import com.ekoome.authorization.entity.Role;
import com.ekoome.authorization.entity.RolePermission;
import com.ekoome.authorization.mapper.PermissionMapper;
import com.ekoome.authorization.mapper.RoleMapper;
import com.ekoome.authorization.repository.MemberRoleRepository;
import com.ekoome.authorization.repository.RolePermissionRepository;
import com.ekoome.authorization.repository.RoleRepository;
import com.ekoome.common.exception.AccessDeniedException;
import com.ekoome.common.exception.BusinessException;
import com.ekoome.common.exception.ConflictException;
import com.ekoome.common.exception.ResourceNotFoundException;
import com.ekoome.organization.entity.OrganizationMember;
import com.ekoome.organization.enums.MembershipStatus;
import com.ekoome.organization.repository.OrganizationMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.ekoome.authorization.service.PermissionCode.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoleService {

    private final RoleRepository roles;
    private final RolePermissionRepository rolePermissions;
    private final MemberRoleRepository assignments;
    private final OrganizationMemberRepository members;
    private final PermissionService permissions;
    private final AuthorizationService authorization;
    private final RoleMapper mapper;
    private final PermissionMapper permissionMapper;

    @Transactional
    public RoleResponse createRole(UUID actorId, UUID organizationId, CreateRoleRequest request) {
        var organization = authorization.lockOrganization(organizationId);
        authorization.requirePermission(actorId, organizationId, ROLE_CREATE);
        String name = ordinaryName(request.name());
        if (roles.existsByNameAndOrganization_Id(name, organizationId)) {
            throw new ConflictException("Role name is already in use");
        }
        var role = roles.saveAndFlush(mapper.toEntity(new CreateRoleRequest(name, request.description()), organization));
        return mapper.toResponse(role, Set.of());
    }

    public RoleResponse getRole(UUID actorId, UUID organizationId, UUID roleId) {
        authorization.requirePermission(actorId, organizationId, ROLE_READ);
        return mapper.toResponse(findRole(organizationId, roleId), responses(findPermissions(organizationId, roleId)));
    }

    public List<RoleResponse> listRoles(UUID actorId, UUID organizationId) {
        authorization.requirePermission(actorId, organizationId, ROLE_READ);
        var byRole = rolePermissions.findAllByRole_Organization_Id(organizationId).stream()
                .collect(Collectors.groupingBy(link -> link.getRole().getId(), Collectors.mapping(
                        link -> permissionMapper.toResponse(link.getPermission()), Collectors.toSet())));
        return roles.findAllByOrganization_Id(organizationId).stream()
                .map(role -> mapper.toResponse(role, byRole.getOrDefault(role.getId(), Set.of())))
                .toList();
    }

    @Transactional
    public RoleResponse updateRole(UUID actorId, UUID organizationId, UUID roleId, UpdateRoleRequest request) {
        authorization.lockOrganization(organizationId);
        authorization.requirePermission(actorId, organizationId, ROLE_UPDATE);
        Role role = findRole(organizationId, roleId);
        requireOrdinaryRole(role);
        String name = ordinaryName(request.name());
        if (!name.equals(role.getName()) && roles.existsByNameAndOrganization_Id(name, organizationId)) {
            throw new ConflictException("Role name is already in use");
        }
        mapper.updateEntity(role, new UpdateRoleRequest(name, request.description()));
        roles.flush();
        return mapper.toResponse(role, responses(findPermissions(organizationId, roleId)));
    }

    @Transactional
    public void deleteRole(UUID actorId, UUID organizationId, UUID roleId) {
        authorization.lockOrganization(organizationId);
        authorization.requirePermission(actorId, organizationId, ROLE_DELETE);
        Role role = findRole(organizationId, roleId);
        requireOrdinaryRole(role);
        if (assignments.existsByRole_IdAndOrganization_Id(roleId, organizationId)) {
            throw new ConflictException("Role is assigned to one or more memberships");
        }
        rolePermissions.deleteAll(findPermissions(organizationId, roleId));
        rolePermissions.flush();
        roles.delete(role);
    }

    @Transactional
    public void assignRole(UUID actorId, UUID organizationId, UUID membershipId, AssignRoleRequest request) {
        var organization = authorization.lockOrganization(organizationId);
        if (request.roleId() == null) {
            throw new BusinessException("Role ID is required");
        }
        var role = requireDelegableRoles(actorId, organizationId, Set.of(request.roleId())).getFirst();
        var member = requireMember(organizationId, membershipId);
        if (member.getStatus() != MembershipStatus.ACTIVE && member.getStatus() != MembershipStatus.INVITED) {
            throw new BusinessException("Membership cannot receive role assignments in its current status");
        }
        if (assignments.existsByMember_IdAndRole_IdAndOrganization_Id(membershipId, role.getId(), organizationId)) {
            throw new ConflictException("Role is already assigned to this membership");
        }
        var assignment = new MemberRole();
        assignment.setMember(member);
        assignment.setRole(role);
        assignment.setOrganization(organization);
        assignments.save(assignment);
    }

    @Transactional
    public void removeRole(UUID actorId, UUID organizationId, UUID membershipId, UUID roleId) {
        authorization.lockOrganization(organizationId);
        requireDelegableRoles(actorId, organizationId, Set.of(roleId));
        requireMember(organizationId, membershipId);
        var assignment = assignments.findByMember_IdAndRole_IdAndOrganization_Id(membershipId, roleId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Role assignment not found"));
        assignments.delete(assignment);
    }

    @Transactional
    public RoleResponse replacePermissions(UUID actorId, UUID organizationId, UUID roleId,
                                           AssignPermissionsRequest request) {
        authorization.lockOrganization(organizationId);
        Set<String> effective = authorization.getEffectivePermissions(actorId, organizationId);
        requireCode(effective, PERMISSION_ASSIGN);
        Role role = findRole(organizationId, roleId);
        requireOrdinaryRole(role);
        var current = findPermissions(organizationId, roleId);
        var desired = permissions.resolvePermissions(request.permissionIds());
        if (current.stream().anyMatch(link -> !effective.contains(link.getPermission().getCode()))
                || desired.stream().anyMatch(permission -> !effective.contains(permission.getCode()))) {
            throw new AccessDeniedException();
        }

        var desiredIds = desired.stream().map(permission -> permission.getId())
                .collect(Collectors.toCollection(HashSet::new));
        var removed = current.stream().filter(link -> !desiredIds.remove(link.getPermission().getId())).toList();
        rolePermissions.deleteAll(removed);
        rolePermissions.saveAll(desired.stream().filter(permission -> desiredIds.contains(permission.getId()))
                .map(permission -> {
                    var link = new RolePermission();
                    link.setRole(role);
                    link.setPermission(permission);
                    return link;
                }).toList());
        return mapper.toResponse(role, desired.stream().map(permissionMapper::toResponse)
                .collect(Collectors.toUnmodifiableSet()));
    }

    public Set<PermissionResponse> getRolePermissions(UUID actorId, UUID organizationId, UUID roleId) {
        authorization.requirePermission(actorId, organizationId, ROLE_READ);
        findRole(organizationId, roleId);
        return responses(findPermissions(organizationId, roleId));
    }

    /** Internal delegation check shared with invitations. Caller must already hold the tenant write lock. */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Role> requireDelegableRoles(UUID actorId, UUID organizationId, Set<UUID> roleIds) {
        Set<String> effective = authorization.getEffectivePermissions(actorId, organizationId);
        requireCode(effective, ROLE_ASSIGN);
        if (roleIds == null || roleIds.isEmpty() || roleIds.stream().anyMatch(id -> id == null)) {
            throw new BusinessException("At least one valid role ID is required");
        }
        var requested = roles.findAllByIdInAndOrganization_Id(roleIds, organizationId);
        if (requested.size() != roleIds.size()) {
            throw new ResourceNotFoundException("One or more roles were not found in this organization");
        }
        requested.forEach(this::requireOrdinaryRole);
        if (rolePermissions.findAllByRole_IdInAndRole_Organization_Id(roleIds, organizationId).stream()
                .anyMatch(link -> !effective.contains(link.getPermission().getCode()))) {
            throw new AccessDeniedException();
        }
        return requested;
    }

    private Role findRole(UUID organizationId, UUID roleId) {
        return roles.findByIdAndOrganization_Id(roleId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found"));
    }

    private OrganizationMember requireMember(UUID organizationId, UUID membershipId) {
        return members.findByIdAndOrganization_Id(membershipId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Membership not found"));
    }

    private List<RolePermission> findPermissions(UUID organizationId, UUID roleId) {
        return rolePermissions.findAllByRole_IdAndRole_Organization_Id(roleId, organizationId);
    }

    private Set<PermissionResponse> responses(List<RolePermission> links) {
        return links.stream().map(link -> permissionMapper.toResponse(link.getPermission()))
                .collect(Collectors.toUnmodifiableSet());
    }

    private void requireOrdinaryRole(Role role) {
        if (AuthorizationService.isOwnerRole(role.getName())) {
            throw new AccessDeniedException();
        }
    }

    private String ordinaryName(String input) {
        if (input == null || input.isBlank() || input.strip().length() > 100) {
            throw new BusinessException("Role name is invalid");
        }
        String name = input.strip();
        if (AuthorizationService.isOwnerRole(name)) {
            throw new AccessDeniedException();
        }
        return name;
    }

    private void requireCode(Set<String> effective, PermissionCode code) {
        if (!effective.contains(code.name())) {
            throw new AccessDeniedException();
        }
    }
}
