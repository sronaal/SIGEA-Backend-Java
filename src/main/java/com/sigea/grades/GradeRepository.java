package com.sigea.grades;

import org.springframework.data.jpa.repository.JpaRepository;

/** Read access to {@code calificaciones}: the grades of a student in an assessment. */
public interface GradeRepository extends JpaRepository<Grade, Long> {
}
