package com.ekoome.identity.service;

import com.ekoome.common.exception.BusinessException;
import com.ekoome.common.exception.ConflictException;
import com.ekoome.common.exception.InvalidAuthenticationException;
import com.ekoome.identity.dto.request.LoginRequest;
import com.ekoome.identity.dto.request.RegisterRequest;
import com.ekoome.identity.dto.response.AuthResponse;
import com.ekoome.identity.dto.response.UserResponse;
import com.ekoome.identity.entity.User;
import com.ekoome.identity.enums.UserStatus;
import com.ekoome.identity.mapper.UserMapper;
import com.ekoome.identity.repository.UserRepository;
import com.ekoome.security.jwt.JwtService;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final UserMapper mapper;
    private final PasswordEncoder passwords;
    private final AuthenticationManager authentication;
    private final RefreshTokenService refreshTokens;
    private final JwtService jwt;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String password = request.password();
        if (password == null || password.isBlank() || password.codePointCount(0, password.length()) < 12
                || !fitsBcrypt(password)) {
            throw new BusinessException("Password must contain at least 12 characters and fit within 72 UTF-8 bytes");
        }
        var user = new User();
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setEmail(EmailAddress.normalize(request.email()));
        user.setPhone(request.phone());
        user.setPasswordHash(passwords.encode(password));
        user.setStatus(UserStatus.ACTIVE);
        try {
            return mapper.toResponse(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && ("uk_users_email_lower".equals(violation.getConstraintName())
                        || "users_email_key".equals(violation.getConstraintName()))) {
                    throw new ConflictException("Email is already registered");
                }
            }
            throw exception;
        }
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        if (!fitsBcrypt(request.password())) {
            throw new InvalidAuthenticationException();
        }
        String email = EmailAddress.normalize(request.email());
        try {
            authentication.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));
        } catch (AuthenticationException exception) {
            throw new InvalidAuthenticationException();
        }
        var user = users.findByEmailIgnoreCase(email)
                .filter(account -> account.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(InvalidAuthenticationException::new);
        user.setLastLoginAt(Instant.now());
        return response(refreshTokens.start(user));
    }

    @Transactional(noRollbackFor = InvalidAuthenticationException.class)
    public AuthResponse refresh(String refreshToken) {
        return response(refreshTokens.rotate(refreshToken));
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.logout(refreshToken);
    }

    private AuthResponse response(RefreshTokenService.IssuedToken issued) {
        var token = jwt.issue(issued.session());
        return new AuthResponse(token.getTokenValue(), issued.value(), "Bearer",
                Duration.between(token.getIssuedAt(), token.getExpiresAt()).toSeconds());
    }

    private boolean fitsBcrypt(String password) {
        return password != null && password.indexOf(0) < 0 && StandardCharsets.UTF_8.newEncoder().canEncode(password)
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
