package com.ekoome.authorization.service;

import com.ekoome.authorization.repository.MemberRoleRepository;
import com.ekoome.authorization.repository.RolePermissionRepository;
import com.ekoome.common.exception.AccessDeniedException;
import com.ekoome.identity.enums.UserStatus;
import com.ekoome.organization.entity.Organization;
import com.ekoome.organization.entity.OrganizationMember;
import com.ekoome.organization.enums.MembershipStatus;
import com.ekoome.organization.enums.OrganizationStatus;
import com.ekoome.organization.repository.OrganizationMemberRepository;
import com.ekoome.organization.repository.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthorizationService {

    public static final String OWNER_ROLE = "OWNER";

    private final OrganizationMemberRepository members;
    private final MemberRoleRepository assignments;
    private final RolePermissionRepository permissions;
    private final OrganizationRepository organizations;

    public boolean hasActiveMembership(UUID actorId, UUID organizationId) {
        return actorId != null && organizationId != null &&
                members.findByUser_IdAndOrganization_Id(actorId, organizationId)
                        .filter(AuthorizationService::isActive).isPresent();
    }

    public Set<UUID> getAssignedRoleIds(UUID actorId, UUID organizationId) {
        var member = members.findByUser_IdAndOrganization_Id(actorId, organizationId)
                .filter(AuthorizationService::isActive).orElseThrow(AccessDeniedException::new);
        return assignments.findAllByMember_IdAndOrganization_Id(member.getId(), organizationId).stream()
                .map(assignment -> assignment.getRole().getId())
                .collect(Collectors.toUnmodifiableSet());
    }

    public Set<String> getEffectivePermissions(UUID actorId, UUID organizationId) {
        if (actorId == null || organizationId == null) {
            return Set.of();
        }
        return Set.copyOf(permissions.findEffectiveCodes(actorId, organizationId));
    }

    public boolean hasPermission(UUID actorId, UUID organizationId, String code) {
        return code != null && getEffectivePermissions(actorId, organizationId).contains(code);
    }

    public void requirePermission(UUID actorId, UUID organizationId, String code) {
        if (!hasPermission(actorId, organizationId, code)) {
            throw new AccessDeniedException();
        }
    }

    public void requirePermission(UUID actorId, UUID organizationId, PermissionCode code) {
        requirePermission(actorId, organizationId, code.name());
    }

    public Set<UUID> getAccessibleOrganizationIds(UUID actorId, PermissionCode code) {
        return actorId == null ? Set.of() : Set.copyOf(
                permissions.findAccessibleOrganizationIds(actorId, code.name()));
    }

    /**
     * All tenant writes acquire this lock before checking permissions or changing membership or RBAC.
     * The caller transaction holds it through commit, including invitation acceptance.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Organization lockOrganization(UUID organizationId) {
        if (organizationId == null) {
            throw new AccessDeniedException();
        }
        return organizations.lockById(organizationId)
                .filter(organization -> organization.getStatus() == OrganizationStatus.ACTIVE)
                .orElseThrow(AccessDeniedException::new);
    }

    public static boolean isOwnerRole(String name) {
        return name != null && OWNER_ROLE.equalsIgnoreCase(
                Normalizer.normalize(name, Normalizer.Form.NFKC).strip());
    }

    private static boolean isActive(OrganizationMember member) {
        return member.getStatus() == MembershipStatus.ACTIVE
                && member.getUser().getStatus() == UserStatus.ACTIVE
                && member.getOrganization().getStatus() == OrganizationStatus.ACTIVE;
    }
}
