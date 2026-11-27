package com.sigea.guardians.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sigea.guardians.GuardianStudentLink;
import com.sigea.students.DocumentType;

/**
 * Read access to {@code estudiantes_acudientes}: the authorized student/guardian relationships.
 * The active relationship is resolved with a single join (students, link, guardian). This
 * repository returns an empty result both for an unknown document and for a student without an
 * active guardian; the anti-enumeration guarantee is the constant 202 response of the portal
 * controller, which does not exist yet.
 */
public interface GuardianStudentRepository extends JpaRepository<GuardianStudentLink, Long> {

    /**
     * Relationships still active for the student identified by its document type and number. The
     * associations are fetched because the mapping reads the guardian's contact email and has to
     * work under {@code spring.jpa.open-in-view: false}, with or without an ambient transaction.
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

    /**
     * Whether the student/guardian pair still has an active relationship. It revalidates the
     * session of a guardian whose link was revoked after the OTP was verified.
     */
    long countByStudentIdAndGuardianIdAndActivoTrue(Long studentId, Long guardianId);
}
