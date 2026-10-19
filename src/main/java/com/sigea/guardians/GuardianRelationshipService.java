package com.sigea.guardians;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.students.DocumentType;

/**
 * Resolves the guardian authorized to access a student, given the student identity document.
 * Only relationships with {@code activo = TRUE} count. An unknown document, a student without a
 * relationship and a revoked relationship are indistinguishable: all of them yield an empty
 * result, never an exception.
 *
 * <p>{@code link.activo} is the only gate today: {@code estudiantes.estado} is not consulted, so
 * the behaviour for an {@code INACTIVO} student is still undefined (pending an OTP unit call).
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
}
