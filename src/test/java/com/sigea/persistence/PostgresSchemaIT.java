package com.sigea.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The production schema ({@code db/migration-postgres}) against a real PostgreSQL 16.
 *
 * <p>The suite runs MySQL, so nothing else would ever execute the PostgreSQL tree. This test
 * closes that gap: Flyway applies the production migrations, and the context boots with
 * {@code ddl-auto=validate}, so a green boot proves the entities match the production DDL.
 *
 * <p>{@code spring.flyway.locations} is overridden here only; every other test keeps the MySQL
 * tree. The driver is pinned because the module-wide test properties point at the Testcontainers
 * JDBC driver used by the {@code jdbc:tc:} MySQL datasource.
 */
@SpringBootTest(properties = {
        "spring.flyway.locations=classpath:db/migration-postgres",
        "spring.datasource.driver-class-name=org.postgresql.Driver"
})
@Testcontainers
class PostgresSchemaIT {

    private static final String POSTGRES_IMAGE = "postgres:16-alpine";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(POSTGRES_IMAGE)
            .withStartupTimeout(Duration.ofSeconds(300));

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Environment environment;

    @Test
    void contextLoadsAgainstRealPostgres() {
        Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);

        assertThat(result).isEqualTo(1);
    }

    /**
     * Every migration of the tree is applied and successful. Asserting the versions, not just the
     * table count, means a migration that silently does nothing is caught too.
     */
    @Test
    void everyPostgresMigrationIsApplied() {
        List<String> applied = jdbcTemplate.queryForList(
                "SELECT version FROM flyway_schema_history "
                        + "WHERE version IS NOT NULL AND success = true ORDER BY installed_rank",
                String.class);

        assertThat(applied).containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9");
    }

    /**
     * The same business tables the MySQL schema produces. This is the parity that matters: the
     * two trees may use different DDL, but production must end up with the same model.
     */
    @Test
    void postgresSchemaHasTheSameBusinessTablesAsMysql() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema = 'public' AND table_type = 'BASE TABLE' "
                        + "AND table_name <> 'flyway_schema_history'",
                String.class);

        assertThat(tables)
                .as("business tables of the model of section 11, in PostgreSQL")
                .containsExactlyInAnyOrder(
                        "estudiantes",
                        "acudientes",
                        "estudiantes_acudientes",
                        "codigos_otp",
                        "refresh_tokens",
                        "grupos_academicos",
                        "asignaturas",
                        "matriculas",
                        "asignaciones_docentes",
                        "asistencias",
                        "actividades",
                        "entregas_actividades",
                        "evaluaciones",
                        "calificaciones",
                        "usuarios",
                        "archivos",
                        "entrega_archivos",
                        "actividad_archivos");
    }

    /**
     * The boot itself is the real validation, but pin the setting so nobody disables it in the
     * production profile without this test noticing.
     */
    @Test
    void hibernateSchemaValidationIsEnforced() {
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
    }
}
