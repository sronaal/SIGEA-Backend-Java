package com.sigea.guardians;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sigea.students.DocumentType;

/**
 * Read access to {@code estudiantes_acudientes}: the authorized student/guardian relationships.
 * The active relationship is resolved with a single join (students, link, guardian) so the
 * portal never has to distinguish "unknown document" from "no authorized guardian".
 */
public interface GuardianStudentRepository extends JpaRepository<GuardianStudentLink, Long> {

    /**
     * Relationships still active for the student identified by its document type and number. The
     * associations are fetched because the caller maps them outside a persistence context
     * (the service is not transactional on its own).
     */
    @Query("""
            select link
            from GuardianStudentLink link
            join fetch link.student student
            join fetch link.guardian guardian
            where student.tipoDocumento = :tipoDocumento
              and student.numeroDocumento = :numeroDocumento
              and link.activo = true
            order by link.id
            """)
    List<GuardianStudentLink> findActiveByStudentDocument(@Param("tipoDocumento") DocumentType tipoDocumento,
            @Param("numeroDocumento") String numeroDocumento);
}
