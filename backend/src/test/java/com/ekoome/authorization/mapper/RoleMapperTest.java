package com.ekoome.authorization.mapper;

import com.ekoome.authorization.dto.request.CreateRoleRequest;
import com.ekoome.authorization.dto.request.UpdateRoleRequest;
import com.ekoome.authorization.dto.response.PermissionResponse;
import com.ekoome.authorization.dto.response.RoleResponse;
import com.ekoome.authorization.entity.Role;
import com.ekoome.organization.entity.Organization;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RoleMapperTest {

    private final RoleMapper mapper = new RoleMapper();

    @Test
    void createsRoleInSuppliedOrganization() {
        Organization organization = new Organization();

        Role role = mapper.toEntity(new CreateRoleRequest("Editor", "Can edit"), organization);

        assertSame(organization, role.getOrganization());
        assertEquals(new RoleResponse(null, null, "Editor", "Can edit", Set.of(), null, null),
                mapper.toResponse(role, Set.of()));
    }

    @Test
    void updatesEditableFieldsAndSnapshotsPermissions() {
        Organization organization = new Organization();
        UUID organizationId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        Instant created = Instant.parse("2026-01-01T00:00:00Z");
        Instant updated = created.plusSeconds(1);
        ReflectionTestUtils.setField(organization, "id", organizationId);
        Role role = mapper.toEntity(new CreateRoleRequest("Editor", "Can edit"), organization);
        ReflectionTestUtils.setField(role, "id", roleId);
        ReflectionTestUtils.setField(role, "createdAt", created);
        ReflectionTestUtils.setField(role, "updatedAt", updated);
        PermissionResponse permission = new PermissionResponse(UUID.randomUUID(),
                "DOCUMENT_READ", "Read documents", "View documents");
        Set<PermissionResponse> permissions = new HashSet<>(Set.of(permission));

        mapper.updateEntity(role, new UpdateRoleRequest("Reader", null));
        RoleResponse response = mapper.toResponse(role, permissions);
        permissions.clear();

        assertSame(organization, role.getOrganization());
        assertEquals(new RoleResponse(roleId, organizationId, "Reader", null,
                Set.of(permission), created, updated), response);
        assertThrows(UnsupportedOperationException.class, () -> response.permissions().remove(permission));
    }
}
