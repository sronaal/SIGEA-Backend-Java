package com.sigea.assessments.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sigea.assessments.Assessment;

/** Read access to {@code evaluaciones}: the weighted assessments of a teaching assignment. */
public interface AssessmentRepository extends JpaRepository<Assessment, Long> {

    /**
     * @param assignmentId the teaching assignment
     * @return the active assessments of the assignment, the only ones that count towards the
     *         100 % weight limit
     */
    List<Assessment> findByAssignmentIdAndActivaTrue(Long assignmentId);

    /**
     * Resolves an assessment together with its teaching assignment in one query, so the ownership
     * chain {@code assessment -> assignment} is never resolved outside the transaction.
     *
     * @param id the assessment of the route
     * @return the assessment with its assignment, or an empty optional when it does not exist
     */
    @Query("SELECT a FROM Assessment a JOIN FETCH a.assignment WHERE a.id = :id")
    Optional<Assessment> findWithAssignmentById(@Param("id") Long id);

}
