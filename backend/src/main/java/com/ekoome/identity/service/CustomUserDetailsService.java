package com.ekoome.identity.service;

import com.ekoome.identity.enums.UserStatus;
import com.ekoome.identity.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    @Override
    public UserDetails loadUserByUsername(String email) {
        var account = users.findByEmailIgnoreCase(EmailAddress.normalize(email))
                .filter(user -> user.getPasswordHash() != null)
                .orElseThrow(() -> new UsernameNotFoundException("Authentication failed"));
        return User.withUsername(account.getEmail())
                .password(account.getPasswordHash())
                .disabled(account.getStatus() != UserStatus.ACTIVE)
                .authorities(java.util.List.of())
                .build();
    }
}
