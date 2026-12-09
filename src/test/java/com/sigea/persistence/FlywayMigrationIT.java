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
import org.testcontainers.mysql.MySQLContainer;

/**
 * Integration test for the persistence slice: the context must boot against a real
 * MySQL instance, Flyway must own the schema, and no business entity is required yet.
 */
@SpringBootTest
@Testcontainers
class FlywayMigrationIT {

    private static final String MYSQL_IMAGE = "mysql:8.0.36";

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer(MYSQL_IMAGE)
            .withCommand(
                    "--innodb-flush-method=nosync",
                    "--innodb-flush-log-at-trx-commit=0",
                    "--skip-log-bin",
                    "--innodb-doublewrite=0")
            .withStartupTimeout(Duration.ofSeconds(300));

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Environment environment;

    @Test
    void contextLoadsAgainstRealDatabase() {
        Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);

        assertThat(result).isEqualTo(1);
    }

    @Test
    void flywayCreatesSchemaHistoryTable() {
        Integer tables = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = DATABASE() AND table_name = 'flyway_schema_history'",
                Integer.class);

        assertThat(tables).isEqualTo(1);
    }

    /**
     * Deliberate expectation change, not a regression: {@code api-foundation} asserted an empty
     * business schema ({@code noBusinessMigrationsAreAppliedYet}). V1 (auth schema) now ships, so
     * the invariant is superseded. The 14-table total (4 auth + 9 academic + the accounts of V5)
     * is reached with the V2..V5 migrations, so the tables are asserted here, not a fixed count.
     */
    @Test
    void businessMigrationsAreApplied() {
        List<String> businessTables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'",
                String.class);

        assertThat(businessTables)
                .isNotEmpty()
                .contains("estudiantes", "acudientes", "estudiantes_acudientes", "codigos_otp");

        assertThat(businessTables)
                .as("business tables of the model of section 11")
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

    @Test
    void hibernateSchemaValidationIsEnforced() {
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
    }
}
