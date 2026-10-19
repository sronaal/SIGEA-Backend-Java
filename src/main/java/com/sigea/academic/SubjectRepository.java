package com.sigea.academic;

import org.springframework.data.jpa.repository.JpaRepository;

/** Read access to {@code asignaturas}: the subject catalog. */
public interface SubjectRepository extends JpaRepository<Subject, Long> {
}
