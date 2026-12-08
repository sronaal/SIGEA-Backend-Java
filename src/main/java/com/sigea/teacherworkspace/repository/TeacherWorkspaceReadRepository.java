package com.sigea.teacherworkspace.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.sigea.academic.TeacherAssignment;

/**
 * Read-only read-model behind the classroom of the teacher. Every number the professor sees is
 * aggregated in SQL from real rows; nothing is computed from a cached domain object and nothing
 * is fabricated.
 *
 * <p>The native queries return raw rows and the {@code default} methods translate them into the
 * records below. The mapping is explicit (and positional) on purpose: the aggregate projections
 * of a native query have no reliable column names, and the read-model is the only place allowed
 * to know the shape of the SQL.
 */
public interface TeacherWorkspaceReadRepository extends Repository<TeacherAssignment, Long> {

    /** A teaching assignment of the professor with the group it teaches and its enrolled students. */
    record AssignmentSummary(Long assignmentId, String subject, String grade, String group, int academicYear,
            Integer period, long studentCount) {
    }

    /**
     * A student of the group with the aggregates of the assignment.
     *
     * @param weightedSum sum of {@code nota * ponderacion} over the graded assessments
     * @param ponderationSum sum of the weights of the graded assessments
     * @param gradedCount number of graded assessments
     * @param requiredCount number of active assessments of the assignment
     * @param totalPonderation sum of the weights of every active assessment of the assignment
     * @param attendanceTotal number of attendance records of the assignment
     * @param attendanceAttended number of attendance records that count as attended
     */
    record StudentSummary(Long studentId, String nombres, String apellidos, String tipoDocumento,
            String numeroDocumento, BigDecimal weightedSum, BigDecimal ponderationSum, long gradedCount,
            long requiredCount, BigDecimal totalPonderation, long attendanceTotal, long attendanceAttended) {
    }

    /** An activity of the assignment, in draft or published state. */
    record ActivitySummary(Long activityId, String title, String type, String description, LocalDate dueDate, String status) {
    }

    /** An assessment of the assignment with its weight and whether it still counts. */
    record AssessmentSummary(Long assessmentId, String name, int weight, Integer period, boolean active) {
    }

    /** An actively enrolled student with the grade of the assessment, or {@code null} without a grade. */
    record GradeRecord(Long studentId, String studentName, BigDecimal grade) {
    }

    /**
     * A column of the gradebook: an active assessment or a weighted activity of the shared 100 %
     * budget, with the due date the average rule needs to decide whether an activity is overdue.
     */
    record GradebookColumnRow(Long id, String label, String origin, int weight, String kind, LocalDate dueDate) {
    }

    /** A persisted cell of the gradebook: the grade of a student in a column and its delivery. */
    record GradebookCellRow(Long studentId, Long itemId, String origin, BigDecimal grade, Long submissionId) {
    }

    @Query(value = """
            SELECT a.id, s.nombre, g.grado, g.grupo, g.anio_lectivo,
                   (SELECT MAX(m2.periodo) FROM matriculas m2
                     WHERE m2.grupo_id = g.id AND m2.estado = 'ACTIVA'),
                   (SELECT COUNT(*) FROM matriculas m
                     WHERE m.grupo_id = g.id AND m.estado = 'ACTIVA')
              FROM asignaciones_docentes a
              JOIN grupos_academicos g ON g.id = a.grupo_id
              JOIN asignaturas s ON s.id = a.asignatura_id
             WHERE a.profesor_id = :professorId
             ORDER BY s.nombre, g.grado, g.grupo
            """, nativeQuery = true)
    List<Object[]> findAssignmentSummaryRows(@Param("professorId") Long professorId);

    @Query(value = """
            SELECT m.estudiante_id, e.nombres, e.apellidos, e.tipo_documento, e.numero_documento,
                   COALESCE(SUM(c.nota * ev.ponderacion), 0),
                   COALESCE(SUM(CASE WHEN c.id IS NOT NULL THEN ev.ponderacion ELSE 0 END), 0),
                   COUNT(c.id),
                   (SELECT COUNT(*) FROM evaluaciones ev2
                     WHERE ev2.asignacion_id = :assignmentId AND ev2.activa = TRUE),
                   (SELECT COALESCE(SUM(ev3.ponderacion), 0) FROM evaluaciones ev3
                     WHERE ev3.asignacion_id = :assignmentId AND ev3.activa = TRUE),
                   (SELECT COUNT(*) FROM asistencias a
                     WHERE a.asignacion_id = :assignmentId AND a.estudiante_id = m.estudiante_id),
                   (SELECT COALESCE(SUM(CASE WHEN a.estado IN ('PRESENTE', 'TARDE', 'JUSTIFICADO')
                                             THEN 1 ELSE 0 END), 0) FROM asistencias a
                     WHERE a.asignacion_id = :assignmentId AND a.estudiante_id = m.estudiante_id)
              FROM matriculas m
              JOIN estudiantes e ON e.id = m.estudiante_id
              LEFT JOIN evaluaciones ev
                     ON ev.asignacion_id = :assignmentId AND ev.activa = TRUE
              LEFT JOIN calificaciones c
                     ON c.evaluacion_id = ev.id AND c.estudiante_id = m.estudiante_id
             WHERE m.grupo_id = :groupId AND m.estado = 'ACTIVA'
             GROUP BY m.estudiante_id, e.nombres, e.apellidos, e.tipo_documento, e.numero_documento
             ORDER BY e.apellidos, e.nombres
            """, nativeQuery = true)
    List<Object[]> findStudentSummaryRows(@Param("groupId") Long groupId,
            @Param("assignmentId") Long assignmentId);

    @Query(value = """
            SELECT act.id, act.titulo, act.tipo, act.descripcion, act.fecha_limite, act.estado
              FROM actividades act
             WHERE act.asignacion_id = :assignmentId
             ORDER BY act.fecha_limite ASC, act.id ASC
            """, nativeQuery = true)
    List<Object[]> findActivityRows(@Param("assignmentId") Long assignmentId);

    @Query(value = """
            SELECT ev.id, ev.nombre, ev.ponderacion, ev.periodo, ev.activa
              FROM evaluaciones ev
             WHERE ev.asignacion_id = :assignmentId
             ORDER BY ev.id ASC
            """, nativeQuery = true)
    List<Object[]> findAssessmentRows(@Param("assignmentId") Long assignmentId);

    /**
     * The accumulated weight is aggregated in SQL and only counts the active assessments, so the
     * service never derives it from the list it returns.
     */
    @Query("""
            SELECT COALESCE(SUM(ev.ponderacion), 0)
              FROM Assessment ev
             WHERE ev.assignment.id = :assignmentId AND ev.activa = true
            """)
    Long findActiveWeight(@Param("assignmentId") Long assignmentId);

    /**
     * Every column of the gradebook in one statement: the active assessments and the weighted
     * activities. The inactive assessments and the activities without a weight are not columns,
     * so they never reach the response. The statement is plain portable SQL (no dialect
     * function); the order of the columns is applied by the mapper, because the due date of an
     * assessment does not exist and cannot share a sort column with the due date of an activity.
     */
    @Query(value = """
            SELECT ev.id, ev.nombre, 'EVALUACION', ev.ponderacion, NULL, NULL, 0
              FROM evaluaciones ev
             WHERE ev.asignacion_id = :assignmentId AND ev.activa = TRUE
            UNION ALL
            SELECT act.id, act.titulo, 'ACTIVIDAD', act.ponderacion, act.tipo, act.fecha_limite, 1
              FROM actividades act
             WHERE act.asignacion_id = :assignmentId AND act.ponderacion IS NOT NULL
            """, nativeQuery = true)
    List<Object[]> findGradebookColumnRows(@Param("assignmentId") Long assignmentId);

    /**
     * Every cell of the gradebook in one statement: the grades of the active assessments and the
     * deliveries of the weighted activities of the actively enrolled students. A student without
     * a row simply has no cell here, so the absence of a row is never fabricated into a grade.
     */
    @Query(value = """
            SELECT m.estudiante_id, c.evaluacion_id, 'EVALUACION', c.nota, NULL
              FROM matriculas m
              JOIN calificaciones c ON c.estudiante_id = m.estudiante_id
             WHERE m.grupo_id = :groupId AND m.estado = 'ACTIVA'
               AND c.evaluacion_id IN (SELECT ev.id FROM evaluaciones ev
                                        WHERE ev.asignacion_id = :assignmentId AND ev.activa = TRUE)
            UNION ALL
            SELECT m.estudiante_id, act.id, 'ACTIVIDAD', s.nota, s.id
              FROM matriculas m
              JOIN entregas_actividades s ON s.estudiante_id = m.estudiante_id
              JOIN actividades act ON act.id = s.actividad_id
             WHERE m.grupo_id = :groupId AND m.estado = 'ACTIVA'
               AND act.asignacion_id = :assignmentId AND act.ponderacion IS NOT NULL
            """, nativeQuery = true)
    List<Object[]> findGradebookCellRows(@Param("groupId") Long groupId,
            @Param("assignmentId") Long assignmentId);

    @Query(value = """
            SELECT e.id, CONCAT(e.nombres, ' ', e.apellidos), c.nota
              FROM matriculas m
              JOIN estudiantes e ON e.id = m.estudiante_id
              JOIN asignaciones_docentes a ON a.id = :assignmentId
              LEFT JOIN calificaciones c
                     ON c.evaluacion_id = :assessmentId AND c.estudiante_id = e.id
             WHERE m.grupo_id = a.grupo_id AND m.estado = 'ACTIVA'
             ORDER BY e.apellidos, e.nombres, e.id
            """, nativeQuery = true)
    List<Object[]> findAssessmentGradeRows(@Param("assignmentId") Long assignmentId,
            @Param("assessmentId") Long assessmentId);

    /** The teaching assignments of the professor. */
    default List<AssignmentSummary> assignmentsOf(Long professorId) {
        return findAssignmentSummaryRows(professorId).stream()
                .map(row -> new AssignmentSummary(asLong(row[0]), (String) row[1], (String) row[2], (String) row[3],
                        (int) asLong(row[4]), row[5] == null ? null : (int) asLong(row[5]), asLong(row[6])))
                .toList();
    }

    /** The students enrolled in the group of the assignment, with the aggregates of the assignment. */
    default List<StudentSummary> studentsOf(Long groupId, Long assignmentId) {
        return findStudentSummaryRows(groupId, assignmentId).stream()
                .map(row -> new StudentSummary(asLong(row[0]), (String) row[1], (String) row[2], (String) row[3],
                        (String) row[4], asBigDecimal(row[5]), asBigDecimal(row[6]), asLong(row[7]), asLong(row[8]),
                        asBigDecimal(row[9]), asLong(row[10]), asLong(row[11])))
                .toList();
    }

    /** Every activity of the assignment, drafts included, ordered by due date and id. */
    default List<ActivitySummary> activitiesOf(Long assignmentId) {
        return findActivityRows(assignmentId).stream()
                .map(row -> new ActivitySummary(asLong(row[0]), (String) row[1], (String) row[2],
                        (String) row[3], asLocalDate(row[4]), (String) row[5]))
                .toList();
    }

    /** Every assessment of the assignment, active or not, ordered by id. */
    default List<AssessmentSummary> assessmentsOf(Long assignmentId) {
        return findAssessmentRows(assignmentId).stream()
                .map(row -> new AssessmentSummary(asLong(row[0]), (String) row[1], (int) asLong(row[2]),
                        row[3] == null ? null : (int) asLong(row[3]), asBoolean(row[4])))
                .toList();
    }

    /** The sum of the weights of the active assessments of the assignment. */
    default int activeWeightOf(Long assignmentId) {
        return Math.toIntExact(findActiveWeight(assignmentId));
    }

    /** The actively enrolled students of the group of the assignment with the grade of the
     * assessment; a student without a grade keeps a {@code null} grade.
     */
    default List<GradeRecord> gradeRecordsOf(Long assignmentId, Long assessmentId) {
        return findAssessmentGradeRows(assignmentId, assessmentId).stream()
                .map(row -> new GradeRecord(asLong(row[0]), (String) row[1], asNullableBigDecimal(row[2])))
                .toList();
    }

    /**
     * Every column of the gradebook of the assignment: the active assessments ordered by id,
     * then the weighted activities ordered by due date and id. The order is applied here and
     * not in SQL, so the statement stays portable across the local MySQL and the PostgreSQL of
     * production.
     */
    default List<GradebookColumnRow> gradebookColumnsOf(Long assignmentId) {
        return findGradebookColumnRows(assignmentId).stream()
                .map(row -> new GradebookColumnRow(asNullableLong(row[0]), (String) row[1], (String) row[2],
                        (int) asLong(row[3]), (String) row[4], asLocalDate(row[5])))
                .sorted(Comparator
                        .comparingInt((GradebookColumnRow row) -> "EVALUACION".equals(row.origin()) ? 0 : 1)
                        .thenComparing(GradebookColumnRow::dueDate,
                                Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
                        .thenComparing(GradebookColumnRow::id))
                .toList();
    }

    /** Every persisted cell of the gradebook of the group, indexed later by student and column. */
    default List<GradebookCellRow> gradebookCellsOf(Long groupId, Long assignmentId) {
        return findGradebookCellRows(groupId, assignmentId).stream()
                .map(row -> new GradebookCellRow(asNullableLong(row[0]), asNullableLong(row[1]), (String) row[2],
                        asNullableBigDecimal(row[3]), asNullableLong(row[4])))
                .toList();
    }

    private static long asLong(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private static Long asNullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private static BigDecimal asBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value instanceof BigDecimal decimal ? decimal : new BigDecimal(value.toString());
    }

    private static BigDecimal asNullableBigDecimal(Object value) {
        if (value == null) {
            return null;
        }
        return value instanceof BigDecimal decimal ? decimal : new BigDecimal(value.toString());
    }

    private static boolean asBoolean(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return asLong(value) != 0L;
    }

    private static LocalDate asLocalDate(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDate date) {
            return date;
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate();
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().toLocalDate();
        }
        return LocalDate.parse(value.toString());
    }

}
