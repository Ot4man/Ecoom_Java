package com.ekoome.identity.service;

import com.ekoome.common.exception.ResourceNotFoundException;
import com.ekoome.identity.dto.request.UpdateUserRequest;
import com.ekoome.identity.entity.User;
import com.ekoome.identity.enums.UserStatus;
import com.ekoome.identity.mapper.UserMapper;
import com.ekoome.identity.repository.UserRepository;

import java.util.Optional;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final UserService service = new UserService(users, new UserMapper());

    @Test
    void retrievesAndUpdatesCurrentProfileWithoutChangingAccountFields() {
        UUID actor = UUID.randomUUID();
        User user = new User();
        user.setStatus(UserStatus.ACTIVE);
        user.setEmail("a@example.test");
        user.setPasswordHash("test-hash");
        user.setEmailVerified(true);
        when(users.findById(actor)).thenReturn(Optional.of(user));

        assertEquals("a@example.test", service.getCurrentProfile(actor).email());
        var updated = service.updateCurrentProfile(actor, new UpdateUserRequest("Ada", "Lovelace", null, null));

        assertEquals("Ada", updated.firstName());
        assertEquals("Lovelace", updated.lastName());
        assertEquals("a@example.test", updated.email());
        assertEquals(UserStatus.ACTIVE, updated.status());
        assertTrue(updated.emailVerified());
        assertEquals("test-hash", user.getPasswordHash());
        assertFalse(updated.toString().contains("test-hash"));
        verify(users).flush();
    }

    @Test
    void reportsMissingUserAndNormalizesEmailLookup() {
        assertThrows(ResourceNotFoundException.class, () -> service.getCurrentProfile(UUID.randomUUID()));
        assertThrows(ResourceNotFoundException.class, () -> service.findByEmail(" ADA@example.test "));
        verify(users).findByEmailIgnoreCase("ada@example.test");
    }
}
