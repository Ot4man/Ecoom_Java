package com.ekoome.identity.repository;

import com.ekoome.identity.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    @Query("select token.session.id from RefreshToken token where token.tokenHash = :hash")
    Optional<UUID> findSessionId(@Param("hash") String hash);

    Optional<RefreshToken> findByTokenHashAndSession_Id(String hash, UUID sessionId);
}
