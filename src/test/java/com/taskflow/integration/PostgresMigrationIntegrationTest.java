package com.taskflow.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts the whole application against a real PostgreSQL with the production profile. That runs the
 * Flyway migrations, including the PostgreSQL-only ones, and then Hibernate validates every entity
 * against the migrated tables, so a migration that has drifted from an entity fails here.
 *
 * Needs Docker. When Docker is not running the test is skipped, not failed.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("prod")
class PostgresMigrationIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("taskflow.jwt.secret", () -> "test-only-secret-0123456789abcdef0123456789");
    }

    @Autowired private JdbcTemplate jdbc;

    @Test
    void migrationsBuildTheSchemaAndHibernateAcceptsIt() {
        // Reaching this line already means Flyway ran and Hibernate's schema validation passed.
        Integer tables = jdbc.queryForObject(
                "select count(*) from information_schema.tables "
                        + "where table_schema in ('user_schema', 'workspace_schema')",
                Integer.class);
        assertThat(tables).isEqualTo(5);

        Integer applied = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success = true", Integer.class);
        assertThat(applied).isGreaterThanOrEqualTo(8);
    }
}
