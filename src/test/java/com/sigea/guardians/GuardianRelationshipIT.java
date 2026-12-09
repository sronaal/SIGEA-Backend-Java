package com.sigea.guardians;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.guardians.repository.GuardianRepository;
import com.sigea.guardians.repository.GuardianStudentRepository;
import com.sigea.guardians.service.GuardianRelationshipService;
import com.sigea.students.DocumentType;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;
import com.sigea.students.StudentStatus;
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
        AuthFixture.StudentFixture student = fixture.student(DocumentType.CEDULA_CIUDADANIA);
        AuthFixture.GuardianFixture guardian = fixture.guardian("María", "Pérez");
        fixture.link(student, guardian, true);

        Optional<ActiveGuardianRelationship> resolved = resolve(DocumentType.CEDULA_CIUDADANIA, student.documento());

        assertThat(resolved).isPresent();
        assertThat(resolved.orElseThrow().studentId()).isEqualTo(student.student().getId());
        assertThat(resolved.orElseThrow().guardianId()).isEqualTo(guardian.guardian().getId());
        assertThat(resolved.orElseThrow().contactEmail()).isEqualTo(guardian.correoContacto());
    }

    @Test
    void revokedRelationshipYieldsEmptyResult() {
        AuthFixture fixture = fixture();
        AuthFixture.StudentFixture student = fixture.student(DocumentType.CEDULA_CIUDADANIA);
        AuthFixture.GuardianFixture guardian = fixture.guardian("Carlos", "Ramírez");
        fixture.link(student, guardian, false);

        Optional<ActiveGuardianRelationship> resolved = resolve(DocumentType.CEDULA_CIUDADANIA, student.documento());

        assertThat(resolved).isEmpty();
    }

    @Test
    void studentWithoutRelationshipYieldsEmptyResult() {
        AuthFixture fixture = fixture();
        AuthFixture.StudentFixture student = fixture.student(DocumentType.TARJETA_IDENTIDAD);

        Optional<ActiveGuardianRelationship> resolved = resolve(DocumentType.TARJETA_IDENTIDAD, student.documento());

        assertThat(resolved).isEmpty();
    }

    @Test
    void unknownDocumentYieldsEmptyResult() {
        Optional<ActiveGuardianRelationship> resolved =
                guardianRelationshipService.resolveActive(DocumentType.REGISTRO_CIVIL, "9999999999");

        assertThat(resolved).isEmpty();
    }

    @Test
    void theOldestRelationshipWinsWhenSeveralGuardiansAreAuthorized() {
        AuthFixture fixture = fixture();
        AuthFixture.StudentFixture student = fixture.student(DocumentType.CEDULA_CIUDADANIA);
        AuthFixture.GuardianFixture firstGuardian = fixture.guardian("María", "Pérez");
        fixture.link(student, firstGuardian, true);
        AuthFixture.GuardianFixture secondGuardian = fixture.guardian("Carlos", "Ramírez");
        fixture.link(student, secondGuardian, true);

        Optional<ActiveGuardianRelationship> resolved = resolve(DocumentType.CEDULA_CIUDADANIA, student.documento());

        assertThat(resolved).isPresent();
        assertThat(resolved.orElseThrow().guardianId()).isEqualTo(firstGuardian.guardian().getId());
        assertThat(resolved.orElseThrow().contactEmail()).isEqualTo(firstGuardian.correoContacto());
    }

    @Test
    void theStateOfTheStudentIsNotConsulted() {
        AuthFixture fixture = fixture();
        String documento = "INACT" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        Student inactive = studentRepository.save(new Student(DocumentType.CEDULA_CIUDADANIA, documento, "Ana",
                "Restrepo", null, StudentStatus.INACTIVO));
        AuthFixture.GuardianFixture guardian = fixture.guardian("María", "Pérez");
        fixture.link(new AuthFixture.StudentFixture(inactive, documento), guardian, true);

        Optional<ActiveGuardianRelationship> resolved = resolve(DocumentType.CEDULA_CIUDADANIA, documento);

        assertThat(resolved).isPresent();
        assertThat(resolved.orElseThrow().guardianId()).isEqualTo(guardian.guardian().getId());
    }

    @Test
    void resolutionIsBoundToTheRequestedDocument() {
        AuthFixture fixture = fixture();
        AuthFixture.StudentFixture first = fixture.student(DocumentType.CEDULA_CIUDADANIA);
        AuthFixture.GuardianFixture firstGuardian = fixture.guardian("María", "Pérez");
        fixture.link(first, firstGuardian, true);
        AuthFixture.StudentFixture second = fixture.student(DocumentType.CEDULA_CIUDADANIA);
        AuthFixture.GuardianFixture secondGuardian = fixture.guardian("Carlos", "Ramírez");
        fixture.link(second, secondGuardian, true);
        Optional<ActiveGuardianRelationship> firstResult = resolve(DocumentType.CEDULA_CIUDADANIA, first.documento());
        Optional<ActiveGuardianRelationship> secondResult = resolve(DocumentType.CEDULA_CIUDADANIA, second.documento());

        assertThat(firstResult).isPresent();
        assertThat(firstResult.orElseThrow().studentId()).isEqualTo(first.student().getId());
        assertThat(firstResult.orElseThrow().guardianId()).isEqualTo(firstGuardian.guardian().getId());
        assertThat(firstResult.orElseThrow().contactEmail()).isEqualTo(firstGuardian.correoContacto());
        assertThat(firstResult.orElseThrow().contactEmail()).isNotEqualTo(secondGuardian.correoContacto());
        assertThat(secondResult.orElseThrow().guardianId()).isEqualTo(secondGuardian.guardian().getId());
        assertThat(secondResult.orElseThrow().contactEmail()).isEqualTo(secondGuardian.correoContacto());
    }

    private Optional<ActiveGuardianRelationship> resolve(DocumentType tipoDocumento, String numeroDocumento) {
        return guardianRelationshipService.resolveActive(tipoDocumento, numeroDocumento);
    }

    private AuthFixture fixture() {
        return new AuthFixture(studentRepository, guardianRepository, guardianStudentRepository);
    }
}
