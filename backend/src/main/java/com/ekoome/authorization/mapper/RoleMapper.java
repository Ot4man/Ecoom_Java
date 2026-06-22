package com.ekoome.authorization.mapper;

import com.ekoome.authorization.dto.request.CreateRoleRequest;
import com.ekoome.authorization.dto.request.UpdateRoleRequest;
import com.ekoome.authorization.dto.response.PermissionResponse;
import com.ekoome.authorization.dto.response.RoleResponse;
import com.ekoome.authorization.entity.Role;
import com.ekoome.organization.entity.Organization;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class RoleMapper {
    public Role toEntity(CreateRoleRequest request, Organization organization) {
        Role role = new Role();
        role.setName(request.name());
        role.setDescription(request.description());
        role.setOrganization(organization);
        return role;
    }

    public void updateEntity(Role role, UpdateRoleRequest request) {
        role.setName(request.name());
        role.setDescription(request.description());
    }

    /**
     * The service must make the organization identifier available within a transaction
     * or through its fetch strategy, and supply the role's permission responses.
     */
    public RoleResponse toResponse(Role role, Set<PermissionResponse> permissions) {
        return new RoleResponse(
                role.getId(),
                role.getOrganization().getId(),
                role.getName(),
                role.getDescription(),
                Set.copyOf(permissions),
                role.getCreatedAt(),
                role.getUpdatedAt()
        );
    }
}
