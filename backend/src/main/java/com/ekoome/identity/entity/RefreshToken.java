package com.ekoome.identity.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private AuthSession session;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant consumedAt;

    public RefreshToken(String tokenHash, AuthSession session, Instant createdAt) {
        this.tokenHash = tokenHash;
        this.session = session;
        this.createdAt = createdAt;
    }

    public void consume(Instant now) {
        consumedAt = now;
    }
}
