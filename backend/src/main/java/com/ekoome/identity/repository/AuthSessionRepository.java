package com.ekoome.identity.repository;

import com.ekoome.identity.entity.AuthSession;
import com.ekoome.identity.enums.UserStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface AuthSessionRepository extends JpaRepository<AuthSession, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select session from AuthSession session where session.id = :id")
    Optional<AuthSession> lockById(@Param("id") UUID id);

    boolean existsByIdAndUser_IdAndUser_StatusAndRevokedAtIsNullAndExpiresAtAfter(
            UUID id, UUID userId, UserStatus status, Instant now);
}
