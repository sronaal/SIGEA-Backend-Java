package com.sigea.academic.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sigea.academic.Enrollment;
import com.sigea.academic.EnrollmentStatus;
import com.sigea.students.Student;

/**
 * Read access to {@code matriculas}: the student/group/period enrollments. The active enrollment
 * and the academic metrics are resolved by the read-model with native SQL, so this repository
 * only exposes the standard CRUD operations plus the enrollment check of the attendance write.
 */
public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    /**
     * @param groupId the academic group of a teaching assignment
     * @param estado the enrollment state to match
     * @param studentIds the students of the batch
     * @return the ids of the students enrolled in the group with that state
     */
    @Query("""
            SELECT DISTINCT e.student.id FROM Enrollment e
            WHERE e.group.id = :groupId AND e.estado = :estado AND e.student.id IN :studentIds
            """)
    List<Long> findStudentIdsByGroupAndStatus(@Param("groupId") Long groupId,
            @Param("estado") EnrollmentStatus estado, @Param("studentIds") Collection<Long> studentIds);

    /**
     * @param groupId the academic group of a teaching assignment
     * @param estado the enrollment state to match
     * @return the students enrolled in the group with that state, ordered by last name and then by
     *         first name
     */
    @Query("""
            SELECT DISTINCT e.student FROM Enrollment e
            WHERE e.group.id = :groupId AND e.estado = :estado
            ORDER BY e.student.apellidos, e.student.nombres
            """)
    List<Student> findStudentsByGroupAndStatus(@Param("groupId") Long groupId,
            @Param("estado") EnrollmentStatus estado);

}
