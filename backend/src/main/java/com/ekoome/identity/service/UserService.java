package com.ekoome.identity.service;

import com.ekoome.common.exception.AccessDeniedException;
import com.ekoome.common.exception.BusinessException;
import com.ekoome.common.exception.ResourceNotFoundException;
import com.ekoome.identity.dto.request.UpdateUserRequest;
import com.ekoome.identity.dto.response.UserResponse;
import com.ekoome.identity.entity.User;
import com.ekoome.identity.enums.UserStatus;
import com.ekoome.identity.mapper.UserMapper;
import com.ekoome.identity.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Actor IDs are supplied by trusted application code. Entity lookups are internal. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository users;
    private final UserMapper mapper;

    public UserResponse getCurrentProfile(UUID actorId) {
        return mapper.toResponse(requireActiveUser(actorId));
    }

    @Transactional
    public UserResponse updateCurrentProfile(UUID actorId, UpdateUserRequest request) {
        User user = requireActiveUser(actorId);
        mapper.updateEntity(user, request);
        users.flush();
        return mapper.toResponse(user);
    }

    public User findById(UUID id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public User findByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new BusinessException("Email is required");
        }
        return users.findByEmailIgnoreCase(EmailAddress.normalize(email))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public User requireActiveUser(UUID id) {
        User user = findById(id);
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AccessDeniedException();
        }
        return user;
    }
}
