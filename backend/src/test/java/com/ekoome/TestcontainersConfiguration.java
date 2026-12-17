package com.ekoome;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    @Bean
    DynamicPropertyRegistrar jwtTestKeys() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var keys = generator.generateKeyPair();
        Path privateKey = writePem("PRIVATE KEY", keys.getPrivate().getEncoded());
        Path publicKey = writePem("PUBLIC KEY", keys.getPublic().getEncoded());
        return registry -> {
            registry.add("ekoome.auth.private-key", () -> privateKey.toUri().toString());
            registry.add("ekoome.auth.public-key", () -> publicKey.toUri().toString());
        };
    }

    private Path writePem(String type, byte[] key) throws Exception {
        Path file = Files.createTempFile("ekoome-test-jwt-", ".pem");
        file.toFile().deleteOnExit();
        String encoded = Base64.getMimeEncoder(64, new byte[] {10}).encodeToString(key);
        return Files.writeString(file, "-----BEGIN " + type + "-----\n" + encoded
                + "\n-----END " + type + "-----\n");
    }

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(DockerImageName.parse("postgres:17"));
	}

}

