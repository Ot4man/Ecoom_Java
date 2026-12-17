package com.ekoome.security.principal;

import com.ekoome.common.exception.InvalidAuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CurrentUserProvider {

    public UUID requireUserId() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token
                && token.isAuthenticated()) {
            return UUID.fromString(token.getToken().getSubject());
        }
        throw new InvalidAuthenticationException();
    }
}
