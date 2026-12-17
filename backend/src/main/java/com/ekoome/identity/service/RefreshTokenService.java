package com.ekoome.identity.service;

import com.ekoome.common.exception.InvalidAuthenticationException;
import com.ekoome.identity.entity.AuthSession;
import com.ekoome.identity.entity.RefreshToken;
import com.ekoome.identity.entity.User;
import com.ekoome.identity.enums.UserStatus;
import com.ekoome.identity.repository.AuthSessionRepository;
import com.ekoome.identity.repository.RefreshTokenRepository;
import com.ekoome.security.jwt.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, noRollbackFor = InvalidAuthenticationException.class)
public class RefreshTokenService {

    private final AuthSessionRepository sessions;
    private final RefreshTokenRepository tokens;
    private final JwtProperties properties;
    private final SecureRandom random = new SecureRandom();

    IssuedToken start(User user) {
        Instant now = Instant.now();
        var session = sessions.save(new AuthSession(user, now, now.plus(properties.refreshLifetime())));
        return issue(session, now);
    }

    IssuedToken rotate(String presentedToken) {
        String hash = hash(presentedToken);
        UUID sessionId = tokens.findSessionId(hash).orElseThrow(InvalidAuthenticationException::new);
        var session = sessions.lockById(sessionId).orElseThrow(InvalidAuthenticationException::new);
        var current = tokens.findByTokenHashAndSession_Id(hash, sessionId)
                .orElseThrow(InvalidAuthenticationException::new);
        Instant now = Instant.now();
        if (session.getRevokedAt() != null || !session.getExpiresAt().isAfter(now)) {
            throw new InvalidAuthenticationException();
        }
        if (current.getConsumedAt() != null || session.getUser().getStatus() != UserStatus.ACTIVE) {
            session.revoke(now);
            throw new InvalidAuthenticationException();
        }

        current.consume(now);
        return issue(session, now);
    }

    void logout(String presentedToken) {
        tokens.findSessionId(hash(presentedToken)).flatMap(sessions::lockById)
                .ifPresent(session -> session.revoke(Instant.now()));
    }

    private IssuedToken issue(AuthSession session, Instant now) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new RefreshToken(hash(raw), session, now));
        return new IssuedToken(session, raw);
    }

    private String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    record IssuedToken(AuthSession session, String value) {
        @Override
        public String toString() {
            return "IssuedToken[redacted]";
        }
    }
}
