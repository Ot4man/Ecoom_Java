package com.ekoome.organization.service;

import com.ekoome.authorization.entity.MemberRole;
import com.ekoome.authorization.entity.Role;
import com.ekoome.authorization.entity.RolePermission;
import com.ekoome.authorization.repository.MemberRoleRepository;
import com.ekoome.authorization.repository.RolePermissionRepository;
import com.ekoome.authorization.repository.RoleRepository;
import com.ekoome.authorization.service.AuthorizationService;
import com.ekoome.authorization.service.PermissionService;
import com.ekoome.common.exception.BusinessException;
import com.ekoome.common.exception.ConflictException;
import com.ekoome.common.exception.ResourceNotFoundException;
import com.ekoome.identity.service.UserService;
import com.ekoome.organization.dto.request.CreateOrganizationRequest;
import com.ekoome.organization.dto.request.UpdateOrganizationRequest;
import com.ekoome.organization.dto.response.OrganizationResponse;
import com.ekoome.organization.entity.OrganizationMember;
import com.ekoome.organization.enums.MembershipStatus;
import com.ekoome.organization.mapper.OrganizationMapper;
import com.ekoome.organization.repository.OrganizationMemberRepository;
import com.ekoome.organization.repository.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import static com.ekoome.authorization.service.AuthorizationService.OWNER_ROLE;
import static com.ekoome.authorization.service.PermissionCode.ORGANIZATION_READ;
import static com.ekoome.authorization.service.PermissionCode.ORGANIZATION_UPDATE;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrganizationService {

    private static final Pattern SLUG_PATTERN = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    private final OrganizationRepository organizations;
    private final OrganizationMemberRepository members;
    private final RoleRepository roles;
    private final MemberRoleRepository assignments;
    private final RolePermissionRepository rolePermissions;
    private final UserService users;
    private final PermissionService permissions;
    private final AuthorizationService authorization;
    private final OrganizationMapper mapper;

    @Transactional
    public OrganizationResponse createOrganization(UUID actorId, CreateOrganizationRequest request) {
        var actor = users.requireActiveUser(actorId);
        String slug = normalizeSlug(request.slug());
        if (organizations.existsBySlug(slug)) {
            throw new ConflictException("Organization slug is already in use");
        }

        var organization = mapper.toEntity(request);
        organization.setSlug(slug);
        try {
            organizations.saveAndFlush(organization);
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && "organizations_slug_key".equals(violation.getConstraintName())) {
                    throw new ConflictException("Organization slug is already in use");
                }
            }
            throw exception;
        }

        var member = new OrganizationMember();
        member.setUser(actor);
        member.setOrganization(organization);
        member.setStatus(MembershipStatus.ACTIVE);
        member.setJoinedAt(Instant.now());
        members.save(member);

        var owner = new Role();
        owner.setName(OWNER_ROLE);
        owner.setDescription("Organization owner");
        owner.setOrganization(organization);
        roles.save(owner);

        rolePermissions.saveAll(permissions.getOwnerPermissions().stream().map(permission -> {
            var link = new RolePermission();
            link.setRole(owner);
            link.setPermission(permission);
            return link;
        }).toList());

        var assignment = new MemberRole();
        assignment.setMember(member);
        assignment.setRole(owner);
        assignment.setOrganization(organization);
        assignments.saveAndFlush(assignment);
        return mapper.toResponse(organization);
    }

    public OrganizationResponse getOrganization(UUID actorId, UUID organizationId) {
        authorization.requirePermission(actorId, organizationId, ORGANIZATION_READ);
        return organizations.findById(organizationId).map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
    }

    public List<OrganizationResponse> listOrganizations(UUID actorId) {
        return organizations.findAllById(authorization.getAccessibleOrganizationIds(actorId, ORGANIZATION_READ))
                .stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public OrganizationResponse updateOrganization(
            UUID actorId, UUID organizationId, UpdateOrganizationRequest request) {
        var organization = authorization.lockOrganization(organizationId);
        authorization.requirePermission(actorId, organizationId, ORGANIZATION_UPDATE);
        organization.setName(request.name());
        organization.setDescription(request.description());
        organization.setEmail(request.email());
        organization.setPhone(request.phone());
        organization.setAddress(request.address());
        organization.setLogoUrl(request.logoUrl());
        organizations.flush();
        return mapper.toResponse(organization);
    }

    public boolean isSlugAvailable(String slug) {
        return !organizations.existsBySlug(normalizeSlug(slug));
    }

    private String normalizeSlug(String slug) {
        if (slug == null) {
            throw new BusinessException("Organization slug is required");
        }
        String normalized = slug.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > 150 || !SLUG_PATTERN.matcher(normalized).matches()) {
            throw new BusinessException("Organization slug format is invalid");
        }
        return normalized;
    }
}
