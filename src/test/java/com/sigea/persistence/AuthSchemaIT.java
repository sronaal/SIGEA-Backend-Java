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
 * Auth schema (V1, {@code crear_tablas_auth}) against a real MySQL 8. The context boots with
 * {@code ddl-auto=validate}, so a green boot proves the four entities match the Flyway DDL. The
 * assertions below pin what {@code validate} does not check: column lengths, unique keys and
 * foreign keys.
 */
@SpringBootTest
@Testcontainers
class AuthSchemaIT {

    private static final String MYSQL_IMAGE = "mysql:8.0.36";
    private static final String COLUMNS_SQL =
            " FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ?";

    /**
     * Expected column contract per table: column name to {@code <column_type>!}, where the trailing
     * {@code !} marks NOT NULL and {@code column_type} is the MySQL rendering ({@code varchar(20)},
     * {@code datetime(6)}, {@code tinyint(1)}, {@code int}, {@code bigint}).
     */
    private static final Map<String, Map<String, String>> EXPECTED_COLUMNS = Map.of(
            "estudiantes", Map.of(
                    "id", "bigint!", "tipo_documento", "varchar(20)!", "numero_documento", "varchar(20)!",
                    "nombres", "varchar(100)!", "apellidos", "varchar(100)!",
                    "correo_institucional", "varchar(255)", "estado", "varchar(20)!",
                    "creado_en", "datetime(6)!", "actualizado_en", "datetime(6)!"),
            "acudientes", Map.of(
                    "id", "bigint!", "nombres", "varchar(100)!", "apellidos", "varchar(100)!",
                    "correo_contacto", "varchar(255)!", "telefono", "varchar(20)",
                    "creado_en", "datetime(6)!"),
            "estudiantes_acudientes", Map.of(
                    "id", "bigint!", "estudiante_id", "bigint!", "acudiente_id", "bigint!",
                    "activo", "tinyint(1)!", "creado_en", "datetime(6)!"),
            "codigos_otp", Map.of(
                    "id", "bigint!", "estudiante_id", "bigint!", "acudiente_id", "bigint!",
                    "codigo_hash", "varchar(64)!", "expira_en", "datetime(6)!",
                    "intentos", "int!", "consumido", "tinyint(1)!", "creado_en", "datetime(6)!"));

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
    void authEntitiesAreRegisteredInTheValidatedPersistenceUnit() {
        List<String> entityNames = entityManagerFactory.getMetamodel().getEntities().stream()
                .map(entity -> entity.getJavaType().getSimpleName())
                .toList();

        assertThat(entityNames).contains("Student", "Guardian", "GuardianStudentLink", "OtpChallenge");
    }

    @Test
    void everyAuthTableMatchesTheEntityColumnContract() {
        EXPECTED_COLUMNS.forEach((table, expectedColumns) -> {
            assertThat(jdbcTemplate.queryForList("SELECT column_name" + COLUMNS_SQL, String.class, table))
                    .as("columns of %s", table)
                    .containsExactlyInAnyOrderElementsOf(expectedColumns.keySet());

            expectedColumns.forEach((column, contract) -> {
                boolean notNull = contract.endsWith("!");
                assertThat(columnType(table, column))
                        .as("%s.%s type", table, column)
                        .isEqualTo(notNull ? contract.substring(0, contract.length() - 1) : contract);
                assertThat(isNullable(table, column))
                        .as("%s.%s nullability", table, column)
                        .isEqualTo(!notNull);
            });
        });
    }

    @Test
    void documentAndContactColumnsAreUnique() {
        assertThat(hasUniqueIndex("estudiantes", "uk_estudiantes_numero_documento")).isTrue();
        assertThat(hasUniqueIndex("acudientes", "uk_acudientes_correo_contacto")).isTrue();
        assertThat(hasUniqueIndex("estudiantes_acudientes", "uk_estudiantes_acudientes")).isTrue();
    }

    @Test
    void linkAndOtpTablesDeclareTheirForeignKeys() {
        assertThat(referencedTables("estudiantes_acudientes"))
                .containsExactlyInAnyOrder("estudiantes", "acudientes");
        assertThat(referencedTables("codigos_otp"))
                .containsExactlyInAnyOrder("estudiantes", "acudientes");
    }

    private String columnType(String table, String column) {
        return jdbcTemplate.queryForObject(
                "SELECT column_type" + COLUMNS_SQL + " AND column_name = ?", String.class, table, column);
    }

    private boolean isNullable(String table, String column) {
        return "YES".equals(jdbcTemplate.queryForObject(
                "SELECT is_nullable" + COLUMNS_SQL + " AND column_name = ?", String.class, table, column));
    }

    private List<String> referencedTables(String table) {
        return jdbcTemplate.queryForList(
                "SELECT referenced_table_name FROM information_schema.key_column_usage "
                        + "WHERE table_schema = DATABASE() AND table_name = ? AND referenced_table_name IS NOT NULL",
                String.class, table);
    }

    private boolean hasUniqueIndex(String table, String indexName) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() "
                        + "AND table_name = ? AND index_name = ? AND non_unique = 0",
                Integer.class, table, indexName);
        return count != null && count > 0;
    }

}
