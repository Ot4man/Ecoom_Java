package com.ekoome.security.config;

import com.ekoome.identity.enums.UserStatus;
import com.ekoome.identity.repository.AuthSessionRepository;
import com.ekoome.identity.service.CustomUserDetailsService;
import com.ekoome.security.jwt.JwtProperties;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(CustomUserDetailsService users, PasswordEncoder encoder) {
        var provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }

    @Bean
    KeyPair jwtSigningKeys(JwtProperties properties, ResourceLoader resources)
            throws IOException, GeneralSecurityException {
        try (var privateFile = resources.getResource(properties.privateKey()).getInputStream();
             var publicFile = resources.getResource(properties.publicKey()).getInputStream()) {
            var privateKey = RsaKeyConverters.pkcs8().convert(privateFile);
            var publicKey = RsaKeyConverters.x509().convert(publicFile);
            if (privateKey == null || publicKey == null || publicKey.getModulus().bitLength() < 2048
                    || !publicKey.getModulus().equals(privateKey.getModulus())) {
                throw new IllegalArgumentException("JWT signing requires matching RSA keys of at least 2048 bits");
            }
            var signature = Signature.getInstance("SHA256withRSA");
            byte[] probe = {1};
            signature.initSign(privateKey);
            signature.update(probe);
            byte[] signed = signature.sign();
            signature.initVerify(publicKey);
            signature.update(probe);
            if (!signature.verify(signed)) {
                throw new IllegalArgumentException("JWT signing keys do not match");
            }
            return new KeyPair(publicKey, privateKey);
        }
    }

    @Bean
    JwtEncoder jwtEncoder(KeyPair jwtSigningKeys) {
        return NimbusJwtEncoder.withKeyPair((RSAPublicKey) jwtSigningKeys.getPublic(),
                (RSAPrivateKey) jwtSigningKeys.getPrivate()).build();
    }

    @Bean
    JwtDecoder jwtDecoder(KeyPair jwtSigningKeys, JwtProperties properties, AuthSessionRepository sessions) {
        var decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) jwtSigningKeys.getPublic())
                .signatureAlgorithm(SignatureAlgorithm.RS256).build();
        var standard = JwtValidators.createDefaultWithIssuer(properties.issuer());
        decoder.setJwtValidator(jwt -> {
            var result = standard.validate(jwt);
            if (result.hasErrors()) {
                return result;
            }
            Instant now = Instant.now();
            if (jwt.getAudience() == null || !jwt.getAudience().contains(properties.audience())
                    || jwt.getIssuedAt() == null || jwt.getIssuedAt().isAfter(now)
                    || jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(now)
                    || !jwt.getExpiresAt().isAfter(jwt.getIssuedAt())
                    || jwt.getExpiresAt().isAfter(jwt.getIssuedAt().plus(properties.accessLifetime()))
                    || jwt.getId() == null || jwt.getId().isBlank()) {
                return invalidToken();
            }
            UUID subject = parseUuid(jwt.getSubject());
            Object sessionClaim = jwt.getClaims().get("sid");
            UUID sessionId = sessionClaim instanceof String value ? parseUuid(value) : null;
            if (subject == null || sessionId == null
                    || !sessions.existsByIdAndUser_IdAndUser_StatusAndRevokedAtIsNullAndExpiresAtAfter(
                            sessionId, subject, UserStatus.ACTIVE, now)) {
                return invalidToken();
            }
            return OAuth2TokenValidatorResult.success();
        });
        return decoder;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, exception) -> {
            response.setHeader("WWW-Authenticate", "Bearer");
            writeProblem(response, 401, "Authentication required");
        };
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler((request, response, exception) ->
                                writeProblem(response, 403, "Access denied")))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login",
                                "/api/auth/refresh", "/api/auth/logout").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource.authenticationEntryPoint(unauthorized)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(token ->
                                new JwtAuthenticationToken(token, List.of()))))
                .build();
    }

    private static UUID parseUuid(String value) {
        if (value == null) {
            return null;
        }
        try {
            UUID id = UUID.fromString(value);
            return id.toString().equals(value) ? id : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static OAuth2TokenValidatorResult invalidToken() {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
    }

    private static void writeProblem(HttpServletResponse response, int status, String title) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.getWriter().printf("{\"title\":\"%s\",\"status\":%d}", title, status);
    }
}
