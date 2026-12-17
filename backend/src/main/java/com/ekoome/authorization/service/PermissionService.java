package com.ekoome.authorization.service;

import com.ekoome.authorization.dto.response.PermissionResponse;
import com.ekoome.authorization.entity.Permission;
import com.ekoome.authorization.mapper.PermissionMapper;
import com.ekoome.authorization.repository.PermissionRepository;
import com.ekoome.common.exception.BusinessException;
import com.ekoome.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.ekoome.authorization.service.PermissionCode.PERMISSION_READ;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PermissionService {

    private final PermissionRepository permissions;
    private final PermissionMapper mapper;
    private final AuthorizationService authorization;

    public List<PermissionResponse> listPermissions(UUID actorId, UUID organizationId) {
        authorization.requirePermission(actorId, organizationId, PERMISSION_READ);
        return permissions.findAll(Sort.by("code")).stream().map(mapper::toResponse).toList();
    }

    public PermissionResponse getPermission(UUID actorId, UUID organizationId, UUID id) {
        authorization.requirePermission(actorId, organizationId, PERMISSION_READ);
        return mapper.toResponse(permissions.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Permission not found")));
    }

    public PermissionResponse getPermissionByCode(UUID actorId, UUID organizationId, String code) {
        authorization.requirePermission(actorId, organizationId, PERMISSION_READ);
        return mapper.toResponse(permissions.findByCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Permission not found")));
    }

    List<Permission> resolvePermissions(Collection<UUID> ids) {
        if (ids == null || ids.stream().anyMatch(id -> id == null)) {
            throw new BusinessException("Permission IDs are required");
        }
        var requestedIds = Set.copyOf(ids);
        var resolved = permissions.findAllById(requestedIds);
        if (resolved.size() != requestedIds.size()) {
            throw new ResourceNotFoundException("One or more permissions were not found");
        }
        return resolved;
    }

    /** Only catalog entries explicitly defined for this phase go to a new OWNER. */
    public List<Permission> getOwnerPermissions() {
        var codes = Arrays.stream(PermissionCode.values()).map(Enum::name).toList();
        var resolved = permissions.findAllByCodeIn(codes);
        if (resolved.size() != codes.size()) {
            throw new IllegalStateException("Tenant permission catalog is incomplete");
        }
        return resolved;
    }
}
