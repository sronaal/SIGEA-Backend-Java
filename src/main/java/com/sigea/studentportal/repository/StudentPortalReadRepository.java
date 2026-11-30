package com.sigea.studentportal.repository;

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
 * Read-only read-model behind the student portal. Every figure the student sees is aggregated in
 * SQL from the real rows of its active enrollments; nothing is computed from a cached domain
 * object and nothing is fabricated.
 *
 * <p>The native queries return raw rows and the {@code default} methods translate them into the
 * records below. The mapping is explicit (and positional) on purpose: the aggregate projections of
 * a native query have no reliable column names, and the read-model is the only place allowed to
 * know the shape of the SQL.
 */
public interface StudentPortalReadRepository extends Repository<Enrollment, Long> {

    /** The most recent active enrollment of a student, with the group it belongs to. */
    record ActiveEnrollment(Long enrollmentId, int period, String grade, String group, int academicYear,
            Long groupId) {
    }

    /**
     * Weighted average aggregates of a student across its active enrollments.
     *
     * @param weightedSum sum of {@code nota * ponderacion} over the graded assessments
     * @param ponderationSum sum of the weights of the graded assessments (ungraded ones excluded)
     * @param gradedCount number of graded assessments
     * @param requiredCount number of active assessments of the enrolled groups
     * @param totalPonderation sum of the weights of every active assessment of the enrolled groups
     */
    record AverageAggregate(BigDecimal weightedSum, BigDecimal ponderationSum, long gradedCount,
            long requiredCount, BigDecimal totalPonderation) {
    }

    /** The same aggregates, grouped by subject. */
    record SubjectAggregate(Long subjectId, String subject, BigDecimal weightedSum, BigDecimal ponderationSum,
            long gradedCount, long requiredCount, BigDecimal totalPonderation) {
    }

    /** An active assessment of an enrolled group with the grade of the student, if any. */
    record GradeItem(Long assessmentId, Long subjectId, String assessment, int weight, BigDecimal grade,
            Integer period) {
    }

    /** Attendance counters of a student across its active enrollments. */
    record AttendanceTotals(long total, long attended) {
    }

    /** A single attendance record of the student. */
    record AttendanceItem(Long assignmentId, String subject, LocalDate date, String status) {
    }

    /** A published activity with the (optional) delivery of the student. */
    record ActivityItem(Long activityId, String title, String subject, LocalDate dueDate, String description,
            Long submissionId, BigDecimal grade, String feedback) {
    }

    /** A delivery of the student with the activity it belongs to. */
    record SubmissionItem(Long submissionId, Long activityId, String title, String subject,
            LocalDateTime submittedAt, BigDecimal grade, String feedback) {
    }

    /** One of the latest grades of the student. */
    record RecentGradeItem(String assessment, String subject, int weight, BigDecimal grade) {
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
            SELECT COALESCE(SUM(c.nota * ev.ponderacion), 0),
                   COALESCE(SUM(ev.ponderacion), 0),
                   COUNT(c.id),
                   (SELECT COUNT(*) FROM evaluaciones ev2
                      JOIN asignaciones_docentes a2 ON a2.id = ev2.asignacion_id
                     WHERE ev2.activa = TRUE
                       AND EXISTS (SELECT 1 FROM matriculas m2
                                    WHERE m2.grupo_id = a2.grupo_id
                                      AND m2.estudiante_id = :estudianteId
                                      AND m2.estado = 'ACTIVA')),
                   (SELECT COALESCE(SUM(ev3.ponderacion), 0) FROM evaluaciones ev3
                      JOIN asignaciones_docentes a3 ON a3.id = ev3.asignacion_id
                     WHERE ev3.activa = TRUE
                       AND EXISTS (SELECT 1 FROM matriculas m3
                                    WHERE m3.grupo_id = a3.grupo_id
                                      AND m3.estudiante_id = :estudianteId
                                      AND m3.estado = 'ACTIVA'))
              FROM calificaciones c
              JOIN evaluaciones ev ON ev.id = c.evaluacion_id AND ev.activa = TRUE
              JOIN asignaciones_docentes a ON a.id = ev.asignacion_id
             WHERE c.estudiante_id = :estudianteId
               AND EXISTS (SELECT 1 FROM matriculas m
                            WHERE m.grupo_id = a.grupo_id
                              AND m.estudiante_id = :estudianteId
                              AND m.estado = 'ACTIVA')
            """, nativeQuery = true)
    List<Object[]> findGeneralAverageRows(@Param("estudianteId") Long estudianteId);

    @Query(value = """
            SELECT s.id, s.nombre,
                   COALESCE(SUM(c.nota * ev.ponderacion), 0),
                   COALESCE(SUM(CASE WHEN c.id IS NOT NULL THEN ev.ponderacion ELSE 0 END), 0),
                   COUNT(c.id),
                   COUNT(ev.id),
                   COALESCE(SUM(ev.ponderacion), 0)
              FROM asignaturas s
              JOIN asignaciones_docentes a ON a.asignatura_id = s.id
              JOIN evaluaciones ev ON ev.asignacion_id = a.id AND ev.activa = TRUE
              LEFT JOIN calificaciones c ON c.evaluacion_id = ev.id AND c.estudiante_id = :estudianteId
             WHERE EXISTS (SELECT 1 FROM matriculas m
                            WHERE m.grupo_id = a.grupo_id
                              AND m.estudiante_id = :estudianteId
                              AND m.estado = 'ACTIVA')
             GROUP BY s.id, s.nombre
             ORDER BY s.nombre
            """, nativeQuery = true)
    List<Object[]> findSubjectAverageRows(@Param("estudianteId") Long estudianteId);

    @Query(value = """
            SELECT ev.id, s.id, ev.nombre, ev.ponderacion, c.nota, ev.periodo
              FROM evaluaciones ev
              JOIN asignaciones_docentes a ON a.id = ev.asignacion_id
              JOIN asignaturas s ON s.id = a.asignatura_id
              LEFT JOIN calificaciones c ON c.evaluacion_id = ev.id AND c.estudiante_id = :estudianteId
             WHERE ev.activa = TRUE
               AND EXISTS (SELECT 1 FROM matriculas m
                            WHERE m.grupo_id = a.grupo_id
                              AND m.estudiante_id = :estudianteId
                              AND m.estado = 'ACTIVA')
             ORDER BY s.nombre, ev.id
            """, nativeQuery = true)
    List<Object[]> findGradeItemRows(@Param("estudianteId") Long estudianteId);

    @Query(value = """
            SELECT COUNT(*),
                   COALESCE(SUM(CASE WHEN a.estado IN ('PRESENTE', 'TARDE', 'JUSTIFICADO')
                                     THEN 1 ELSE 0 END), 0)
              FROM asistencias a
              JOIN asignaciones_docentes ad ON ad.id = a.asignacion_id
             WHERE a.estudiante_id = :estudianteId
               AND EXISTS (SELECT 1 FROM matriculas m
                            WHERE m.grupo_id = ad.grupo_id
                              AND m.estudiante_id = :estudianteId
                              AND m.estado = 'ACTIVA')
            """, nativeQuery = true)
    List<Object[]> findAttendanceTotalsRows(@Param("estudianteId") Long estudianteId);

    @Query(value = """
            SELECT ad.id, s.nombre, a.fecha, a.estado
              FROM asistencias a
              JOIN asignaciones_docentes ad ON ad.id = a.asignacion_id
              JOIN asignaturas s ON s.id = ad.asignatura_id
             WHERE a.estudiante_id = :estudianteId
               AND EXISTS (SELECT 1 FROM matriculas m
                            WHERE m.grupo_id = ad.grupo_id
                              AND m.estudiante_id = :estudianteId
                              AND m.estado = 'ACTIVA')
             ORDER BY a.fecha DESC, ad.id ASC
            """, nativeQuery = true)
    List<Object[]> findAttendanceRecordRows(@Param("estudianteId") Long estudianteId);

    @Query(value = """
            SELECT act.id, act.titulo, s.nombre, act.fecha_limite, act.descripcion,
                   e.id, e.nota, e.observacion
              FROM actividades act
              JOIN asignaciones_docentes ad ON ad.id = act.asignacion_id
              JOIN asignaturas s ON s.id = ad.asignatura_id
              LEFT JOIN entregas_actividades e
                     ON e.actividad_id = act.id AND e.estudiante_id = :estudianteId
             WHERE act.estado = 'PUBLICADA'
               AND EXISTS (SELECT 1 FROM matriculas m
                            WHERE m.grupo_id = ad.grupo_id
                              AND m.estudiante_id = :estudianteId
                              AND m.estado = 'ACTIVA')
             ORDER BY CASE WHEN act.fecha_limite IS NULL THEN 1 ELSE 0 END,
                      act.fecha_limite ASC, act.id ASC
            """, nativeQuery = true)
    List<Object[]> findActivityRows(@Param("estudianteId") Long estudianteId);

    @Query(value = """
            SELECT e.id, act.id, act.titulo, s.nombre, e.fecha_entrega, e.nota, e.observacion
              FROM entregas_actividades e
              JOIN actividades act ON act.id = e.actividad_id
              JOIN asignaciones_docentes ad ON ad.id = act.asignacion_id
              JOIN asignaturas s ON s.id = ad.asignatura_id
             WHERE e.estudiante_id = :estudianteId
             ORDER BY e.fecha_entrega DESC, e.id DESC
            """, nativeQuery = true)
    List<Object[]> findSubmissionRows(@Param("estudianteId") Long estudianteId);

    @Query(value = """
            SELECT ev.nombre, s.nombre, ev.ponderacion, c.nota
              FROM calificaciones c
              JOIN evaluaciones ev ON ev.id = c.evaluacion_id AND ev.activa = TRUE
              JOIN asignaciones_docentes a ON a.id = ev.asignacion_id
              JOIN asignaturas s ON s.id = a.asignatura_id
             WHERE c.estudiante_id = :estudianteId
               AND EXISTS (SELECT 1 FROM matriculas m
                            WHERE m.grupo_id = a.grupo_id
                              AND m.estudiante_id = :estudianteId
                              AND m.estado = 'ACTIVA')
             ORDER BY c.actualizado_en DESC, c.id DESC
             LIMIT 5
            """, nativeQuery = true)
    List<Object[]> findRecentGradeRows(@Param("estudianteId") Long estudianteId);

    /** The most recent active enrollment of the student, if any. */
    default Optional<ActiveEnrollment> findActiveEnrollment(Long estudianteId) {
        return findActiveEnrollmentRows(estudianteId).stream().findFirst().map(row -> new ActiveEnrollment(
                asLong(row[0]),
                (int) asLong(row[1]),
                (String) row[2],
                (String) row[3],
                (int) asLong(row[4]),
                asLong(row[5])));
    }

    /** The weighted average aggregates of the student across its active enrollments. */
    default AverageAggregate generalAverage(Long estudianteId) {
        return findGeneralAverageRows(estudianteId).stream().findFirst()
                .map(row -> new AverageAggregate(asBigDecimal(row[0]), asBigDecimal(row[1]), asLong(row[2]),
                        asLong(row[3]), asBigDecimal(row[4])))
                .orElseGet(() -> new AverageAggregate(BigDecimal.ZERO, BigDecimal.ZERO, 0L, 0L, BigDecimal.ZERO));
    }

    /** The averages of the student grouped by subject. */
    default List<SubjectAggregate> subjectAverages(Long estudianteId) {
        return findSubjectAverageRows(estudianteId).stream()
                .map(row -> new SubjectAggregate(asLong(row[0]), (String) row[1], asBigDecimal(row[2]),
                        asBigDecimal(row[3]), asLong(row[4]), asLong(row[5]), asBigDecimal(row[6])))
                .toList();
    }

    /** The active assessments of the enrolled groups with the grade of the student, if any. */
    default List<GradeItem> gradeItems(Long estudianteId) {
        return findGradeItemRows(estudianteId).stream()
                .map(row -> new GradeItem(asLong(row[0]), asLong(row[1]), (String) row[2], (int) asLong(row[3]),
                        asNullableBigDecimal(row[4]), row[5] == null ? null : (int) asLong(row[5])))
                .toList();
    }

    /** The attendance counters of the student across its active enrollments. */
    default AttendanceTotals attendanceTotals(Long estudianteId) {
        return findAttendanceTotalsRows(estudianteId).stream().findFirst()
                .map(row -> new AttendanceTotals(asLong(row[0]), asLong(row[1])))
                .orElseGet(() -> new AttendanceTotals(0L, 0L));
    }

    /** The attendance records of the student. */
    default List<AttendanceItem> attendanceRecords(Long estudianteId) {
        return findAttendanceRecordRows(estudianteId).stream()
                .map(row -> new AttendanceItem(asLong(row[0]), (String) row[1], asLocalDate(row[2]),
                        (String) row[3]))
                .toList();
    }

    /** The published activities of the enrolled groups with the delivery of the student. */
    default List<ActivityItem> activities(Long estudianteId) {
        return findActivityRows(estudianteId).stream()
                .map(row -> new ActivityItem(asLong(row[0]), (String) row[1], (String) row[2],
                        asLocalDate(row[3]), (String) row[4], row[5] == null ? null : asLong(row[5]),
                        asNullableBigDecimal(row[6]), (String) row[7]))
                .toList();
    }

    /** The deliveries of the student. */
    default List<SubmissionItem> submissions(Long estudianteId) {
        return findSubmissionRows(estudianteId).stream()
                .map(row -> new SubmissionItem(asLong(row[0]), asLong(row[1]), (String) row[2], (String) row[3],
                        asLocalDateTime(row[4]), asNullableBigDecimal(row[5]), (String) row[6]))
                .toList();
    }

    /** The latest grades of the student. */
    default List<RecentGradeItem> recentGrades(Long estudianteId) {
        return findRecentGradeRows(estudianteId).stream()
                .map(row -> new RecentGradeItem((String) row[0], (String) row[1], (int) asLong(row[2]),
                        asNullableBigDecimal(row[3])))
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

    private static LocalDateTime asLocalDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().atStartOfDay();
        }
        return LocalDateTime.parse(value.toString());
    }

}
