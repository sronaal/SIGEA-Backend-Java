package com.sigea.guardianaccess.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
     * Weighted average aggregates of a student inside a group.
     *
     * @param weightedSum sum of {@code nota * ponderacion} over the graded assessments
     * @param ponderationSum sum of the weights of the graded assessments (ungraded ones excluded)
     * @param gradedCount number of graded assessments
     * @param requiredCount number of active assessments of the group
     * @param totalPonderation sum of the weights of every active assessment of the group
     */
    record WeightedAverage(BigDecimal weightedSum, BigDecimal ponderationSum, long gradedCount,
            long requiredCount, BigDecimal totalPonderation) {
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

    @Query(value = """
            SELECT COALESCE(SUM(c.nota * e.ponderacion), 0),
                   COALESCE(SUM(e.ponderacion), 0),
                   COUNT(c.id),
                   (SELECT COUNT(*) FROM evaluaciones e2
                      JOIN asignaciones_docentes a2 ON a2.id = e2.asignacion_id
                     WHERE a2.grupo_id = :grupoId AND e2.activa = TRUE),
                   (SELECT COALESCE(SUM(e3.ponderacion), 0) FROM evaluaciones e3
                      JOIN asignaciones_docentes a3 ON a3.id = e3.asignacion_id
                     WHERE a3.grupo_id = :grupoId AND e3.activa = TRUE)
              FROM calificaciones c
              JOIN evaluaciones e ON e.id = c.evaluacion_id
              JOIN asignaciones_docentes a ON a.id = e.asignacion_id
             WHERE c.estudiante_id = :estudianteId
               AND a.grupo_id = :grupoId
               AND e.activa = TRUE
            """, nativeQuery = true)
    List<Object[]> findWeightedAverageRows(@Param("estudianteId") Long estudianteId,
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

    /** The weighted average aggregates of the student inside the group. */
    default WeightedAverage weightedAverage(Long estudianteId, Long grupoId) {
        return findWeightedAverageRows(estudianteId, grupoId).stream().findFirst().map(row -> new WeightedAverage(
                asBigDecimal(row[0]),
                asBigDecimal(row[1]),
                asLong(row[2]),
                asLong(row[3]),
                asBigDecimal(row[4]))).orElseGet(() -> new WeightedAverage(BigDecimal.ZERO, BigDecimal.ZERO, 0L, 0L,
                BigDecimal.ZERO));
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
