package com.sigea.grades.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sigea.grades.Grade;

/** Read access to {@code calificaciones}: the grades of a student in an assessment. */
public interface GradeRepository extends JpaRepository<Grade, Long> {

    /**
     * @param assessmentId the assessment of the batch
     * @param studentIds the students of the batch
     * @return the existing grades of those students in the assessment, so a re-submission updates
     *         the row instead of inserting a second one
     */
    List<Grade> findByAssessmentIdAndStudentIdIn(Long assessmentId, Collection<Long> studentIds);

}
