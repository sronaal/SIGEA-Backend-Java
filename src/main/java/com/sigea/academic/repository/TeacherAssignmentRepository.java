package com.sigea.academic.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sigea.academic.TeacherAssignment;

import jakarta.persistence.LockModeType;

/** Read access to {@code asignaciones_docentes}: the teaching assignments of a group/subject. */
public interface TeacherAssignmentRepository extends JpaRepository<TeacherAssignment, Long> {

    /**
     * Loads the assignment with a pessimistic write lock ({@code SELECT ... FOR UPDATE}). Every
     * academic write that consumes the shared weight budget takes this lock first, so two
     * concurrent creations of the same assignment cannot both pass the 100 % check: the second
     * waits for the first to commit and then re-reads the already written weight.
     *
     * @param id the teaching assignment
     * @return the locked assignment, or an empty optional when it does not exist
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TeacherAssignment t WHERE t.id = :id")
    Optional<TeacherAssignment> findByIdForUpdate(@Param("id") Long id);

}
