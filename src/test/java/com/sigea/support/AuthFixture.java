package com.sigea.support;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import com.sigea.guardians.Guardian;
import com.sigea.guardians.repository.GuardianRepository;
import com.sigea.guardians.GuardianStudentLink;
import com.sigea.guardians.repository.GuardianStudentRepository;
import com.sigea.students.DocumentType;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;
import com.sigea.students.StudentStatus;

/**
 * Minimal auth fixtures (student, guardian and their relationship) for integration tests. Rows are
 * inserted through the repositories so the entity lifecycle is exercised. It never depends on the
 * local seed: every test declares exactly the rows its assertions need.
 *
 * <p>Isolation contract: the test datasource is one shared {@code jdbc:tc} schema reused by every
 * Spring context, so a fixture can never assume an empty table. Every student document and every
 * guardian email carries a run-unique token plus a monotonic sequence, so a row leaked by a
 * non-transactional test can never collide with the global unique keys
 * ({@code uk_estudiantes_numero_documento}, {@code uk_acudientes_correo_contacto}).
 */
public class AuthFixture {

    public record StudentFixture(Student student, String documento) {}

    public record GuardianFixture(Guardian guardian, String correoContacto) {}

    private static final String RUN_TOKEN = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    private static final AtomicLong SEQUENCE = new AtomicLong();

    private final StudentRepository studentRepository;
    private final GuardianRepository guardianRepository;
    private final GuardianStudentRepository guardianStudentRepository;

    public AuthFixture(StudentRepository studentRepository, GuardianRepository guardianRepository,
            GuardianStudentRepository guardianStudentRepository) {
        this.studentRepository = studentRepository;
        this.guardianRepository = guardianRepository;
        this.guardianStudentRepository = guardianStudentRepository;
    }

    public StudentFixture student(DocumentType tipoDocumento) {
        String documento = RUN_TOKEN + String.format("%012d", SEQUENCE.incrementAndGet());
        Student student = new Student(tipoDocumento, documento, "Ana", "Restrepo", null, StudentStatus.ACTIVO);
        return new StudentFixture(studentRepository.save(student), documento);
    }

    public GuardianFixture guardian(String nombres, String apellidos) {
        String correoContacto = "guardian-" + RUN_TOKEN + "-" + SEQUENCE.incrementAndGet() + "@example.com";
        Guardian guardian = guardianRepository.save(new Guardian(nombres, apellidos, correoContacto, null));
        return new GuardianFixture(guardian, correoContacto);
    }

    public GuardianStudentLink link(StudentFixture student, GuardianFixture guardian, boolean activo) {
        return guardianStudentRepository.save(new GuardianStudentLink(student.student(), guardian.guardian(), activo));
    }
}
