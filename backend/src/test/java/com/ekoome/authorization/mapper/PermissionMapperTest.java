package com.ekoome.authorization.mapper;

import com.ekoome.authorization.dto.response.PermissionResponse;
import com.ekoome.authorization.entity.Permission;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PermissionMapperTest {

    private final PermissionMapper mapper = new PermissionMapper();

    @Test
    void mapsPermissionIdentifierAndDetails() {
        Permission permission = new Permission();
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(permission, "id", id);
        permission.setCode("DOCUMENT_READ");
        permission.setName("Read documents");
        permission.setDescription("View documents");

        assertEquals(new PermissionResponse(id, "DOCUMENT_READ", "Read documents",
                "View documents"), mapper.toResponse(permission));
    }
}
