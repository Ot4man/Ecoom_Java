package com.ekoome.authorization.service;

import com.ekoome.authorization.entity.Permission;
import com.ekoome.authorization.mapper.PermissionMapper;
import com.ekoome.authorization.repository.PermissionRepository;
import com.ekoome.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PermissionServiceTest {

    @Test
    void resolvesKnownIdsAndRejectsPartiallyUnknownSelection() {
        var repository = mock(PermissionRepository.class);
        var service = new PermissionService(repository, new PermissionMapper(), mock(AuthorizationService.class));
        var permission = new Permission();
        UUID known = UUID.randomUUID();
        UUID unknown = UUID.randomUUID();
        when(repository.findAllById(Set.of(known))).thenReturn(List.of(permission));
        when(repository.findAllById(Set.of(known, unknown))).thenReturn(List.of(permission));

        assertEquals(List.of(permission), service.resolvePermissions(List.of(known, known)));
        assertEquals(List.of(), service.resolvePermissions(Set.of()));
        assertThrows(ResourceNotFoundException.class, () -> service.resolvePermissions(Set.of(known, unknown)));
    }
}
