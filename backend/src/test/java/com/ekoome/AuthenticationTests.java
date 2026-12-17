package com.ekoome;

import com.ekoome.identity.enums.UserStatus;
import com.ekoome.identity.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class AuthenticationTests {

    private static final String PASSWORD = "Test-only credential!";
    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = new JsonMapper();

    @LocalServerPort private int port;
    @Autowired private UserRepository users;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtEncoder encoder;
    @Autowired private JwtDecoder decoder;

    @Test
    void registersLogsInAndRejectsReplayedRefreshTokens() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        var registration = register(email.toUpperCase(java.util.Locale.ROOT), PASSWORD);
        assertEquals(201, registration.statusCode());
        var profile = json.readTree(registration.body());
        assertEquals(email, profile.get("email").asString());
        assertFalse(profile.get("emailVerified").asBoolean());
        assertFalse(profile.has("passwordHash"));
        assertEquals(409, register(email, PASSWORD).statusCode());
        assertEquals(401, login(email, "incorrect").statusCode());

        var login = login(email, PASSWORD);
        assertEquals(200, login.statusCode());
        assertEquals("no-store", login.headers().firstValue("Cache-Control").orElseThrow());
        var initial = json.readTree(login.body());
        String access = initial.get("accessToken").asString();
        String refresh = initial.get("refreshToken").asString();
        assertTrue(refresh.matches("[A-Za-z0-9_-]{43}"));
        assertEquals(200, info(access));
        assertEquals(401, info(null));
        assertEquals(401, info("x" + access));
        assertNotNull(users.findByEmailIgnoreCase(email).orElseThrow().getLastLoginAt());
        assertFalse(users.findByEmailIgnoreCase(email).orElseThrow().getPasswordHash().equals(PASSWORD));
        assertEquals(0, jdbc.queryForObject("select count(*) from refresh_tokens where token_hash = ?",
                Integer.class, refresh));

        var rotated = json.readTree(requireSuccess(post("refresh", Map.of("refreshToken", refresh))).body());
        assertFalse(refresh.equals(rotated.get("refreshToken").asString()));
        assertEquals(200, info(rotated.get("accessToken").asString()));
        assertEquals(401, post("refresh", Map.of("refreshToken", refresh)).statusCode());
        assertEquals(401, post("refresh", Map.of("refreshToken", rotated.get("refreshToken").asString())).statusCode());
        assertEquals(401, info(rotated.get("accessToken").asString()));
    }

    @Test
    void enforcesBcryptByteLimitActiveStatusAndLogout() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        assertEquals(400, register(email, "é".repeat(37)).statusCode());
        assertEquals(201, register(email, PASSWORD).statusCode());
        JsonNode tokens = json.readTree(requireSuccess(login(email, PASSWORD)).body());
        String refresh = tokens.get("refreshToken").asString();
        assertEquals(204, post("logout", Map.of("refreshToken", refresh)).statusCode());
        assertEquals(204, post("logout", Map.of("refreshToken", refresh)).statusCode());
        assertEquals(401, info(tokens.get("accessToken").asString()));
        assertEquals(401, post("refresh", Map.of("refreshToken", refresh)).statusCode());

        JsonNode activeSession = json.readTree(requireSuccess(login(email, PASSWORD)).body());
        var user = users.findByEmailIgnoreCase(email).orElseThrow();
        user.setStatus(UserStatus.SUSPENDED);
        users.saveAndFlush(user);
        assertEquals(401, login(email, PASSWORD).statusCode());
        assertEquals(401, info(activeSession.get("accessToken").asString()));
        assertEquals(401, post("refresh", Map.of("refreshToken", activeSession.get("refreshToken").asString())).statusCode());
    }

    private HttpResponse<String> register(String email, String password) throws Exception {
        return post("register", Map.of("firstName", "Test", "lastName", "User", "email", email, "password", password));
    }

    @Test
    void rejectsWrongClaimsEvenWithAValidSignature() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        assertEquals(201, register(email, PASSWORD).statusCode());
        var tokens = json.readTree(requireSuccess(login(email, PASSWORD)).body());
        var original = decoder.decode(tokens.get("accessToken").asString());
        Instant past = Instant.now().minusSeconds(120);

        var claims = JwtClaimsSet.builder().claims(values -> values.putAll(original.getClaims()))
                .issuer(original.getClaimAsString("iss")).build();
        assertEquals(401, info(sign(JwtClaimsSet.from(claims).audience(List.of("wrong-audience")).build())));
        assertEquals(401, info(sign(JwtClaimsSet.from(claims).issuer("wrong-issuer").build())));
        assertEquals(401, info(sign(JwtClaimsSet.from(claims).subject("invalid-uuid").build())));
        assertEquals(401, info(sign(JwtClaimsSet.from(claims).issuedAt(past.minusSeconds(30)).expiresAt(past).build())));
    }

    @Test
    void serializesConcurrentUseOfTheSameRefreshToken() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        assertEquals(201, register(email, PASSWORD).statusCode());
        var tokens = json.readTree(requireSuccess(login(email, PASSWORD)).body());
        var body = Map.of("refreshToken", tokens.get("refreshToken").asString());

        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> post("refresh", body));
            var second = pool.submit(() -> post("refresh", body));
            var a = first.get(20, TimeUnit.SECONDS);
            var b = second.get(20, TimeUnit.SECONDS);
            assertEquals(List.of(200, 401), java.util.stream.Stream.of(a.statusCode(), b.statusCode()).sorted().toList());
            var rotated = json.readTree((a.statusCode() == 200 ? a : b).body());
            assertEquals(401, info(rotated.get("accessToken").asString()));
        }
    }

    private String sign(JwtClaimsSet claims) {
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }

    private HttpResponse<String> login(String email, String password) throws Exception {
        return post("login", Map.of("email", email, "password", password));
    }

    private HttpResponse<String> requireSuccess(HttpResponse<String> response) {
        assertEquals(200, response.statusCode());
        return response;
    }

    private HttpResponse<String> post(String path, Map<String, String> body) throws Exception {
        var request = HttpRequest.newBuilder(uri("/api/auth/" + path)).timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private int info(String accessToken) throws Exception {
        var request = HttpRequest.newBuilder(uri("/actuator/info")).timeout(Duration.ofSeconds(15));
        if (accessToken != null) {
            request.header("Authorization", "Bearer " + accessToken);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
