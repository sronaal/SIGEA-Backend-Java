package com.sigea.support;

import com.sigea.guardians.Guardian;
import com.sigea.guardians.GuardianRepository;
import com.sigea.guardians.GuardianStudentLink;
import com.sigea.guardians.GuardianStudentRepository;
import com.sigea.students.DocumentType;
import com.sigea.students.Student;
import com.sigea.students.StudentRepository;
import com.sigea.students.StudentStatus;

/**
 * Minimal auth fixtures (student, guardian and their relationship) for integration tests. Rows are
 * inserted through the repositories so the entity lifecycle is exercised. It never depends on the
 * local seed: every test declares exactly the rows its assertions need.
 */
public class AuthFixture {

    private final StudentRepository studentRepository;
    private final GuardianRepository guardianRepository;
    private final GuardianStudentRepository guardianStudentRepository;

    public AuthFixture(StudentRepository studentRepository, GuardianRepository guardianRepository,
            GuardianStudentRepository guardianStudentRepository) {
        this.studentRepository = studentRepository;
        this.guardianRepository = guardianRepository;
        this.guardianStudentRepository = guardianStudentRepository;
    }

    public Student student(DocumentType tipoDocumento, String numeroDocumento) {
        return studentRepository.save(new Student(tipoDocumento, numeroDocumento, "Ana", "Restrepo",
                "ana.restrepo@colegio.edu", StudentStatus.ACTIVO));
    }

    public Guardian guardian(String nombres, String apellidos, String correoContacto) {
        return guardianRepository.save(new Guardian(nombres, apellidos, correoContacto, null));
    }

    public GuardianStudentLink link(Student student, Guardian guardian, boolean activo) {
        return guardianStudentRepository.save(new GuardianStudentLink(student, guardian, activo));
    }
}
