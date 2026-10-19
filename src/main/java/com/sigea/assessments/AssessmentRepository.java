package com.sigea.assessments;

import org.springframework.data.jpa.repository.JpaRepository;

/** Read access to {@code evaluaciones}: the weighted assessments of a teaching assignment. */
public interface AssessmentRepository extends JpaRepository<Assessment, Long> {
}
