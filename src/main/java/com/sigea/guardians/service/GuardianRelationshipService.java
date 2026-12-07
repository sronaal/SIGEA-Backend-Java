package com.sigea.guardians.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.guardians.ActiveGuardianRelationship;
import com.sigea.guardians.Guardian;
import com.sigea.guardians.GuardianStudentLink;
import com.sigea.guardians.repository.GuardianStudentRepository;
import com.sigea.students.DocumentType;

/**
 * Resolves the guardian authorized to access a student, given the student identity document.
 * Only relationships with {@code activo = TRUE} count. An unknown document, a student without a
 * relationship and a revoked relationship are indistinguishable: all of them yield an empty
 * result, never an exception.
 *
 * <p>{@code link.activo} is the only gate today: {@code estudiantes.estado} is not consulted, so
 * the behaviour for an {@code INACTIVO} student is still undefined (pending an OTP unit call).
 *
 * <p>Provisioning rule: a student may have up to two authorized guardians, and the oldest
 * relationship (the first registered one) wins the resolution. The limit is a provisioning
 * convention, not a database constraint, so the schema does not enforce it.
 */
@Service
public class GuardianRelationshipService {

    private final GuardianStudentRepository guardianStudentRepository;

    public GuardianRelationshipService(GuardianStudentRepository guardianStudentRepository) {
        this.guardianStudentRepository = guardianStudentRepository;
    }

    /**
     * @return the active relationship for the document, or {@link Optional#empty()} when there is
     *         none. When several guardians are authorized for the same student the oldest
     *         relationship wins, so the result is deterministic.
     */
    @Transactional(readOnly = true)
    public Optional<ActiveGuardianRelationship> resolveActive(DocumentType tipoDocumento, String numeroDocumento) {
        return guardianStudentRepository.findActiveByStudentDocument(tipoDocumento, numeroDocumento).stream()
                .findFirst()
                .map(this::toRelationship);
    }

    private ActiveGuardianRelationship toRelationship(GuardianStudentLink link) {
        Guardian guardian = link.getGuardian();
        return new ActiveGuardianRelationship(link.getStudent().getId(), guardian.getId(),
                guardian.getCorreoContacto());
    }

    /**
     * Revalidates the relationship of a validated session: a revoked link is not active anymore
     * and the guardian loses the access to that student.
     *
     * <p>Same rule as {@link #resolveActive}: {@code link.activo} is the only gate, the state of
     * the student is not consulted.
     */
    @Transactional(readOnly = true)
    public boolean isActive(Long studentId, Long guardianId) {
        return guardianStudentRepository.countByStudentIdAndGuardianIdAndActivoTrue(studentId, guardianId) > 0;
    }
}
