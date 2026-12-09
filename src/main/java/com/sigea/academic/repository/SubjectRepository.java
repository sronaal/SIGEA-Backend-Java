package com.sigea.academic.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sigea.academic.Subject;

/** Read access to {@code asignaturas}: the subject catalog. */
public interface SubjectRepository extends JpaRepository<Subject, Long> {
}
