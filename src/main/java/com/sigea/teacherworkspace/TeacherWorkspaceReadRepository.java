package com.sigea.teacherworkspace;

import java.math.BigDecimal;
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

    private static long asLong(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private static BigDecimal asBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value instanceof BigDecimal decimal ? decimal : new BigDecimal(value.toString());
    }

}
