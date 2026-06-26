package com.ekoome.identity.mapper;

import com.ekoome.identity.dto.request.UpdateUserRequest;
import com.ekoome.identity.dto.response.UserResponse;
import com.ekoome.identity.entity.User;
import com.ekoome.identity.enums.UserStatus;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class UserMapperTest {

    private final UserMapper mapper = new UserMapper();

    @Test
    void mapsPublicProfileAndUpdatesOnlyEditableFields() {
        User user = new User();
        UUID id = UUID.randomUUID();
        Instant created = Instant.parse("2026-01-01T00:00:00Z");
        Instant updated = created.plusSeconds(1);
        Instant lastLogin = updated.plusSeconds(1);
        ReflectionTestUtils.setField(user, "id", id);
        ReflectionTestUtils.setField(user, "createdAt", created);
        ReflectionTestUtils.setField(user, "updatedAt", updated);
        user.setEmail("ada@example.test");
        user.setPasswordHash("test-only-hash");
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(true);
        user.setLastLoginAt(lastLogin);

        mapper.updateEntity(user, new UpdateUserRequest("Ada", "Lovelace", "555-0100", "/ada.png"));

        UserResponse response = mapper.toResponse(user);
        assertEquals(new UserResponse(id, "Ada", "Lovelace", "ada@example.test", "555-0100",
                "/ada.png", UserStatus.ACTIVE, true, created, updated), response);
        assertFalse(response.toString().contains("test-only-hash"));
        assertEquals("test-only-hash", user.getPasswordHash());
        assertEquals(lastLogin, user.getLastLoginAt());

        mapper.updateEntity(user, new UpdateUserRequest("Ada", "Lovelace", null, null));

        assertNull(user.getPhone());
        assertNull(user.getAvatarUrl());
    }
}
