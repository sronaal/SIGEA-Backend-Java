package com.sigea.guardianaccess.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.sigea.academic.Enrollment;

/**
 * Read-only academic read-model behind {@code GET /api/v1/guardian-access/profile}. Every number
 * the guardian sees is aggregated in SQL from real rows; nothing is computed from a cached domain
 * object and nothing is fabricated.
 *
 * <p>The native queries return raw rows and the {@code default} methods translate them into the
 * records below. The mapping is explicit (and positional) on purpose: the aggregate projections
 * of a native query have no reliable column names, and the read-model is the only place allowed
 * to know the shape of the SQL.
 */
public interface GuardianProfileReadRepository extends Repository<Enrollment, Long> {

    /** The most recent active enrollment of a student, with the group it belongs to. */
    record ActiveEnrollment(Long enrollmentId, int period, String grade, String group, int academicYear,
            Long groupId) {
    }

    /**
     * One gradeable item of the group: an active assessment or a published activity that carries
     * weight in the shared 100 % budget. The row is the raw material of the single academic rule;
     * no average is aggregated in SQL, so the guardian can never see a number the professor does
     * not see.
     *
     * @param submissionId delivery of the student behind an activity, {@code null} without one
     * @param dueDate due date of an activity, {@code null} for an assessment
     * @param activityType pedagogical type of an activity, {@code null} for an assessment
     */
    record GradeItemRow(Long subjectId, String subject, Long itemId, String label, String origin, int weight,
            BigDecimal grade, Long submissionId, LocalDate dueDate, Integer period, String activityType) {
    }

    /** Attendance counters of a student inside a group. */
    record AttendanceTotals(long total, long attended) {
    }

    /** A published activity with the (optional) delivery of the student. */
    record ActivityItem(String subject, String title, LocalDate dueDate, Long submissionId,
            BigDecimal submissionGrade) {
    }

    @Query(value = """
            SELECT m.id, m.periodo, g.grado, g.grupo, g.anio_lectivo, g.id
              FROM matriculas m
              JOIN grupos_academicos g ON g.id = m.grupo_id
             WHERE m.estudiante_id = :estudianteId
               AND m.estado = 'ACTIVA'
             ORDER BY m.periodo DESC, m.id DESC
             LIMIT 1
            """, nativeQuery = true)
    List<Object[]> findActiveEnrollmentRows(@Param("estudianteId") Long estudianteId);

    /**
     * Every gradeable item of the student inside the group in one statement: the active
     * assessments and the published activities that carry weight. The statement is plain portable
     * SQL and the display order is applied by the mapper.
     */
    @Query(value = """
            SELECT s.id, s.nombre, ev.id, ev.nombre, 'EVALUACION', ev.ponderacion,
                   c.nota, NULL, NULL, ev.periodo, NULL
              FROM evaluaciones ev
              JOIN asignaciones_docentes a ON a.id = ev.asignacion_id
              JOIN asignaturas s ON s.id = a.asignatura_id
              LEFT JOIN calificaciones c ON c.evaluacion_id = ev.id AND c.estudiante_id = :estudianteId
             WHERE a.grupo_id = :grupoId AND ev.activa = TRUE
            UNION ALL
            SELECT s.id, s.nombre, act.id, act.titulo, 'ACTIVIDAD', act.ponderacion,
                   ent.nota, ent.id, act.fecha_limite, NULL, act.tipo
              FROM actividades act
              JOIN asignaciones_docentes a ON a.id = act.asignacion_id
              JOIN asignaturas s ON s.id = a.asignatura_id
              LEFT JOIN entregas_actividades ent
                     ON ent.actividad_id = act.id AND ent.estudiante_id = :estudianteId
             WHERE a.grupo_id = :grupoId
               AND act.estado = 'PUBLICADA'
               AND act.ponderacion IS NOT NULL
            """, nativeQuery = true)
    List<Object[]> findGradeItemRows(@Param("estudianteId") Long estudianteId,
            @Param("grupoId") Long grupoId);

    @Query(value = """
            SELECT COUNT(*),
                   COALESCE(SUM(CASE WHEN a.estado IN ('PRESENTE', 'TARDE', 'JUSTIFICADO')
                                     THEN 1 ELSE 0 END), 0)
              FROM asistencias a
              JOIN asignaciones_docentes ad ON ad.id = a.asignacion_id
             WHERE a.estudiante_id = :estudianteId
               AND ad.grupo_id = :grupoId
            """, nativeQuery = true)
    List<Object[]> findAttendanceRows(@Param("estudianteId") Long estudianteId,
            @Param("grupoId") Long grupoId);

    @Query(value = """
            SELECT s.nombre, act.titulo, act.fecha_limite, e.id, e.nota
              FROM actividades act
              JOIN asignaciones_docentes ad ON ad.id = act.asignacion_id
              JOIN asignaturas s ON s.id = ad.asignatura_id
              LEFT JOIN entregas_actividades e
                     ON e.actividad_id = act.id AND e.estudiante_id = :estudianteId
             WHERE ad.grupo_id = :grupoId
               AND act.estado = 'PUBLICADA'
             ORDER BY act.fecha_limite DESC
             LIMIT 10
            """, nativeQuery = true)
    List<Object[]> findPublishedActivityRows(@Param("estudianteId") Long estudianteId,
            @Param("grupoId") Long grupoId);

    /** The active enrollment of the student, if any. */
    default Optional<ActiveEnrollment> findActiveEnrollment(Long estudianteId) {
        return findActiveEnrollmentRows(estudianteId).stream().findFirst().map(row -> new ActiveEnrollment(
                asLong(row[0]),
                (int) asLong(row[1]),
                (String) row[2],
                (String) row[3],
                (int) asLong(row[4]),
                asLong(row[5])));
    }

    /**
     * Every gradeable item of the student inside the group, ordered as the guardian reads them:
     * assessments first by id, then activities by due date and id. The order lives here and not in
     * SQL so the statement stays portable across the local MySQL and the PostgreSQL of production.
     */
    default List<GradeItemRow> gradeItemRowsOf(Long estudianteId, Long grupoId) {
        return findGradeItemRows(estudianteId, grupoId).stream()
                .map(row -> new GradeItemRow(asLong(row[0]), (String) row[1], asLong(row[2]), (String) row[3],
                        (String) row[4], (int) asLong(row[5]), asNullableBigDecimal(row[6]),
                        row[7] == null ? null : asLong(row[7]), asLocalDate(row[8]),
                        row[9] == null ? null : (int) asLong(row[9]), (String) row[10]))
                .sorted(Comparator
                        .comparingInt((GradeItemRow item) -> "EVALUACION".equals(item.origin()) ? 0 : 1)
                        .thenComparing(GradeItemRow::dueDate,
                                Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
                        .thenComparing(GradeItemRow::itemId))
                .toList();
    }

    /** The attendance counters of the student inside the group. */
    default AttendanceTotals attendanceTotals(Long estudianteId, Long grupoId) {
        return findAttendanceRows(estudianteId, grupoId).stream().findFirst()
                .map(row -> new AttendanceTotals(asLong(row[0]), asLong(row[1])))
                .orElseGet(() -> new AttendanceTotals(0L, 0L));
    }

    /** The published activities of the group with the delivery of the student. */
    default List<ActivityItem> publishedActivities(Long estudianteId, Long grupoId) {
        return findPublishedActivityRows(estudianteId, grupoId).stream()
                .map(row -> new ActivityItem((String) row[0], (String) row[1], asLocalDate(row[2]),
                        row[3] == null ? null : asLong(row[3]), row[4] == null ? null : asBigDecimal(row[4])))
                .toList();
    }

    private static long asLong(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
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
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.toLocalDate();
        }
        return LocalDate.parse(value.toString());
    }

}
