package com.sigea.guardians;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.students.DocumentType;
import com.sigea.students.Student;
import com.sigea.students.StudentRepository;
import com.sigea.support.AuthFixture;

/**
 * Slice B2: resolving the active student/guardian relationship. Only links with {@code activo = TRUE}
 * count; an unknown document, a student without a link and a revoked link all yield an empty result,
 * because the resolution must never reveal whether the document exists.
 */
@SpringBootTest
@Transactional
class GuardianRelationshipIT {

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private GuardianRepository guardianRepository;

    @Autowired
    private GuardianStudentRepository guardianStudentRepository;

    @Autowired
    private GuardianRelationshipService guardianRelationshipService;

    @Test
    void activeRelationshipResolvesGuardianAndContactEmail() {
        AuthFixture fixture = fixture();
        Student student = fixture.student(DocumentType.CEDULA_CIUDADANIA, "1000000001");
        Guardian guardian = fixture.guardian("María", "Pérez", "maria.perez@example.com");
        fixture.link(student, guardian, true);

        Optional<ActiveGuardianRelationship> resolved =
                guardianRelationshipService.resolveActive(DocumentType.CEDULA_CIUDADANIA, "1000000001");

        assertThat(resolved).isPresent();
        assertThat(resolved.orElseThrow().studentId()).isEqualTo(student.getId());
        assertThat(resolved.orElseThrow().guardianId()).isEqualTo(guardian.getId());
        assertThat(resolved.orElseThrow().contactEmail()).isEqualTo("maria.perez@example.com");
    }

    @Test
    void revokedRelationshipYieldsEmptyResult() {
        AuthFixture fixture = fixture();
        Student student = fixture.student(DocumentType.CEDULA_CIUDADANIA, "1000000002");
        Guardian guardian = fixture.guardian("Carlos", "Ramírez", "carlos.ramirez@example.com");
        fixture.link(student, guardian, false);

        Optional<ActiveGuardianRelationship> resolved =
                guardianRelationshipService.resolveActive(DocumentType.CEDULA_CIUDADANIA, "1000000002");

        assertThat(resolved).isEmpty();
    }

    @Test
    void studentWithoutRelationshipYieldsEmptyResult() {
        AuthFixture fixture = fixture();
        fixture.student(DocumentType.TARJETA_IDENTIDAD, "1000000003");

        Optional<ActiveGuardianRelationship> resolved =
                guardianRelationshipService.resolveActive(DocumentType.TARJETA_IDENTIDAD, "1000000003");

        assertThat(resolved).isEmpty();
    }

    @Test
    void unknownDocumentYieldsEmptyResult() {
        Optional<ActiveGuardianRelationship> resolved =
                guardianRelationshipService.resolveActive(DocumentType.REGISTRO_CIVIL, "9999999999");

        assertThat(resolved).isEmpty();
    }

    private AuthFixture fixture() {
        return new AuthFixture(studentRepository, guardianRepository, guardianStudentRepository);
    }
}
