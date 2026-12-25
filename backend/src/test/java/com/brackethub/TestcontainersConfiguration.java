package com.brackethub;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    public PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>(DockerImageName.parse("postgres:18-alpine"))
                .withCopyFileToContainer(
                        MountableFile.forHostPath("../db/schema.sql"),
                        "/docker-entrypoint-initdb.d/01-schema.sql")
                .withCopyFileToContainer(
                        MountableFile.forHostPath("../db/seed.sql"),
                        "/docker-entrypoint-initdb.d/02-seed.sql");
    }
}