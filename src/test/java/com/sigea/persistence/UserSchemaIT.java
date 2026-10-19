package com.sigea.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Accounts schema (V5) against a real MySQL 8. The context boots with {@code ddl-auto=validate},
 * so a green boot proves the entity matches the Flyway DDL. The assertions below pin what
 * {@code validate} does not check: column types, unique keys and foreign keys.
 */
@SpringBootTest
@Testcontainers
class UserSchemaIT {

    private static final String MYSQL_IMAGE = "mysql:8.0.36";
    private static final String COLUMNS_SQL =
            " FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ?";

    private static final Map<String, String> EXPECTED_COLUMNS = Map.ofEntries(
            Map.entry("id", "bigint!"),
            Map.entry("correo", "varchar(255)!"),
            Map.entry("nombres", "varchar(100)"),
            Map.entry("apellidos", "varchar(100)"),
            Map.entry("password_hash", "varchar(100)!"),
            Map.entry("rol", "varchar(20)!"),
            Map.entry("estado", "varchar(20)!"),
            Map.entry("estudiante_id", "bigint"),
            Map.entry("creado_en", "datetime(6)!"),
            Map.entry("actualizado_en", "datetime(6)!"),
            Map.entry("ultimo_acceso_en", "datetime(6)"));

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
    private EntityManagerFactory entityManagerFactory;

    @Test
    void userAccountEntityIsRegisteredInTheValidatedPersistenceUnit() {
        List<String> entityNames = entityManagerFactory.getMetamodel().getEntities().stream()
                .map(entity -> entity.getJavaType().getSimpleName())
                .toList();

        assertThat(entityNames).contains("UserAccount");
    }

    @Test
    void theUserTableMatchesTheColumnContract() {
        assertThat(jdbcTemplate.queryForList("SELECT column_name" + COLUMNS_SQL, String.class, "usuarios"))
                .containsExactlyInAnyOrderElementsOf(EXPECTED_COLUMNS.keySet());

        EXPECTED_COLUMNS.forEach((column, contract) -> {
            boolean notNull = contract.endsWith("!");
            assertThat(columnType(column))
                    .as("usuarios.%s type", column)
                    .isEqualTo(notNull ? contract.substring(0, contract.length() - 1) : contract);
            assertThat(isNullable(column))
                    .as("usuarios.%s nullability", column)
                    .isEqualTo(!notNull);
        });
    }

    @Test
    void theUserTableDeclaresItsUniqueKeys() {
        assertThat(uniqueIndexColumns("uk_usuarios_correo")).containsExactly("correo");
        assertThat(uniqueIndexColumns("uk_usuarios_estudiante")).containsExactly("estudiante_id");
    }

    @Test
    void theUserTableReferencesStudents() {
        assertThat(referencedTables("usuarios")).containsExactly("estudiantes");
    }

    /** PQ-8 closed: the teaching assignment now points at an account. */
    @Test
    void theTeachingAssignmentReferencesTheUserTable() {
        assertThat(referencedTables("asignaciones_docentes"))
                .containsExactlyInAnyOrder("grupos_academicos", "asignaturas", "usuarios");
        assertThat(foreignKeyColumns("asignaciones_docentes")).contains("profesor_id");
        assertThat(isNullableColumn("asignaciones_docentes", "profesor_id")).isTrue();
    }

    private String columnType(String column) {
        return jdbcTemplate.queryForObject(
                "SELECT column_type" + COLUMNS_SQL + " AND column_name = ?", String.class, "usuarios", column);
    }

    private boolean isNullable(String column) {
        return "YES".equals(jdbcTemplate.queryForObject(
                "SELECT is_nullable" + COLUMNS_SQL + " AND column_name = ?", String.class, "usuarios", column));
    }

    private boolean isNullableColumn(String table, String column) {
        return "YES".equals(jdbcTemplate.queryForObject(
                "SELECT is_nullable" + COLUMNS_SQL + " AND column_name = ?", String.class, table, column));
    }

    private List<String> referencedTables(String table) {
        return jdbcTemplate.queryForList(
                "SELECT referenced_table_name FROM information_schema.key_column_usage "
                        + "WHERE table_schema = DATABASE() AND table_name = ? AND referenced_table_name IS NOT NULL",
                String.class, table);
    }

    private List<String> foreignKeyColumns(String table) {
        return jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.key_column_usage "
                        + "WHERE table_schema = DATABASE() AND table_name = ? AND referenced_table_name IS NOT NULL",
                String.class, table);
    }

    private List<String> uniqueIndexColumns(String indexName) {
        return jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.statistics WHERE table_schema = DATABASE() "
                        + "AND table_name = 'usuarios' AND index_name = ? AND non_unique = 0 ORDER BY seq_in_index",
                String.class, indexName);
    }

}
