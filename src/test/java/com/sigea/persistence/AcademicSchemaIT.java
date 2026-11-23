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
 * Academic schema (V2, V3, V4) against a real MySQL 8. The context boots with
 * {@code ddl-auto=validate}, so a green boot proves the entities match the Flyway DDL. The
 * assertions below pin what {@code validate} does not check: column types, unique keys and
 * foreign keys.
 */
@SpringBootTest
@Testcontainers
class AcademicSchemaIT {

    private static final String MYSQL_IMAGE = "mysql:8.0.36";
    private static final String COLUMNS_SQL =
            " FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ?";

    /**
     * Expected column contract per table: column name to {@code <column_type>!}, where the trailing
     * {@code !} marks NOT NULL and {@code column_type} is the MySQL rendering ({@code varchar(20)},
     * {@code datetime(6)}, {@code tinyint(1)}, {@code int}, {@code bigint}, {@code decimal(2,1)},
     * {@code date}, {@code text}).
     */
    private static final Map<String, Map<String, String>> EXPECTED_COLUMNS = Map.of(
            "grupos_academicos", Map.of(
                    "id", "bigint!", "grado", "varchar(10)!", "grupo", "varchar(10)!",
                    "anio_lectivo", "int!", "creado_en", "datetime(6)!"),
            "asignaturas", Map.of(
                    "id", "bigint!", "nombre", "varchar(100)!", "creado_en", "datetime(6)!"),
            "matriculas", Map.of(
                    "id", "bigint!", "estudiante_id", "bigint!", "grupo_id", "bigint!",
                    "periodo", "int!", "estado", "varchar(20)!", "creado_en", "datetime(6)!"),
            "asignaciones_docentes", Map.of(
                    "id", "bigint!", "profesor_id", "bigint", "grupo_id", "bigint!",
                    "asignatura_id", "bigint!", "creado_en", "datetime(6)!"),
            "evaluaciones", Map.of(
                    "id", "bigint!", "asignacion_id", "bigint!", "nombre", "varchar(150)!",
                    "ponderacion", "int!", "periodo", "int", "activa", "tinyint(1)!",
                    "creado_en", "datetime(6)!"),
            "calificaciones", Map.of(
                    "id", "bigint!", "evaluacion_id", "bigint!", "estudiante_id", "bigint!",
                    "nota", "decimal(2,1)!", "creado_en", "datetime(6)!", "actualizado_en", "datetime(6)!"),
            "asistencias", Map.of(
                    "id", "bigint!", "estudiante_id", "bigint!", "asignacion_id", "bigint!",
                    "fecha", "date!", "estado", "varchar(20)!",
                    "creado_en", "datetime(6)!", "actualizado_en", "datetime(6)!"),
            "actividades", Map.of(
                    "id", "bigint!", "asignacion_id", "bigint!", "titulo", "varchar(150)!",
                    "tipo", "varchar(20)!", "ponderacion", "int",
                    "descripcion", "text", "fecha_limite", "date", "estado", "varchar(20)!",
                    "creado_en", "datetime(6)!", "actualizado_en", "datetime(6)"),
            "entregas_actividades", Map.ofEntries(
                    Map.entry("id", "bigint!"), Map.entry("actividad_id", "bigint!"),
                    Map.entry("estudiante_id", "bigint!"), Map.entry("contenido", "text"),
                    Map.entry("archivo_ref", "varchar(255)"), Map.entry("fecha_entrega", "datetime(6)"),
                    Map.entry("nota", "decimal(2,1)"), Map.entry("observacion", "varchar(500)"),
                    Map.entry("creado_en", "datetime(6)!"), Map.entry("actualizado_en", "datetime(6)"),
                    Map.entry("calificado_en", "datetime(6)"), Map.entry("calificado_por", "bigint")));

    /**
     * Expected unique keys: table, index name and the ordered list of columns it covers.
     */
    private static final List<UniqueKey> EXPECTED_UNIQUE_KEYS = List.of(
            new UniqueKey("grupos_academicos", "uk_grupos_academicos_grado_grupo_anio",
                    List.of("grado", "grupo", "anio_lectivo")),
            new UniqueKey("asignaturas", "uk_asignaturas_nombre", List.of("nombre")),
            new UniqueKey("matriculas", "uk_matriculas_estudiante_grupo_periodo",
                    List.of("estudiante_id", "grupo_id", "periodo")),
            new UniqueKey("asignaciones_docentes", "uk_asignaciones_docentes_grupo_asignatura",
                    List.of("grupo_id", "asignatura_id")),
            new UniqueKey("calificaciones", "uk_calificaciones_estudiante_evaluacion",
                    List.of("estudiante_id", "evaluacion_id")),
            new UniqueKey("asistencias", "uk_asistencias_estudiante_asignacion_fecha",
                    List.of("estudiante_id", "asignacion_id", "fecha")),
            new UniqueKey("entregas_actividades", "uk_entregas_actividades_actividad_estudiante",
                    List.of("actividad_id", "estudiante_id")));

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
    void academicEntitiesAreRegisteredInTheValidatedPersistenceUnit() {
        List<String> entityNames = entityManagerFactory.getMetamodel().getEntities().stream()
                .map(entity -> entity.getJavaType().getSimpleName())
                .toList();

        assertThat(entityNames)
                .contains("AcademicGroup", "Subject", "Enrollment", "TeacherAssignment");
    }

    @Test
    void everyAcademicTableMatchesTheColumnContract() {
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
    void academicTablesDeclareTheirUniqueKeys() {
        EXPECTED_UNIQUE_KEYS.forEach(key -> assertThat(uniqueIndexColumns(key.table(), key.indexName()))
                .as("unique index %s", key.indexName())
                .containsExactlyElementsOf(key.columns()));
    }

    @Test
    void academicTablesDeclareTheirForeignKeys() {
        assertThat(referencedTables("matriculas"))
                .containsExactlyInAnyOrder("estudiantes", "grupos_academicos");
        assertThat(referencedTables("asignaciones_docentes"))
                .containsExactlyInAnyOrder("grupos_academicos", "asignaturas", "usuarios");
        assertThat(referencedTables("evaluaciones"))
                .containsExactlyInAnyOrder("asignaciones_docentes");
        assertThat(referencedTables("calificaciones"))
                .containsExactlyInAnyOrder("evaluaciones", "estudiantes");
        assertThat(referencedTables("asistencias"))
                .containsExactlyInAnyOrder("estudiantes", "asignaciones_docentes");
        assertThat(referencedTables("actividades"))
                .containsExactlyInAnyOrder("asignaciones_docentes");
        assertThat(referencedTables("entregas_actividades"))
                .containsExactlyInAnyOrder("actividades", "estudiantes");
    }

    /**
     * PQ-8 closed by V5: {@code profesor_id} is still a flat column (the entity keeps it that
     * way), but the database now guarantees that it points at an account.
     */
    @Test
    void teacherAssignmentPointsAtAnAccountAndStaysNullable() {
        assertThat(foreignKeyColumns("asignaciones_docentes")).contains("profesor_id");
        assertThat(isNullable("asignaciones_docentes", "profesor_id")).isTrue();
    }

    @Test
    void enrollmentPeriodIsMandatory() {
        assertThat(isNullable("matriculas", "periodo")).isFalse();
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

    private List<String> foreignKeyColumns(String table) {
        return jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.key_column_usage "
                        + "WHERE table_schema = DATABASE() AND table_name = ? AND referenced_table_name IS NOT NULL",
                String.class, table);
    }

    private List<String> uniqueIndexColumns(String table, String indexName) {
        return jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.statistics WHERE table_schema = DATABASE() "
                        + "AND table_name = ? AND index_name = ? AND non_unique = 0 ORDER BY seq_in_index",
                String.class, table, indexName);
    }

    /** A unique index of the academic schema and the columns it covers, in order. */
    private record UniqueKey(String table, String indexName, List<String> columns) {
    }

}
