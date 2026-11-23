package com.sigea.students;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Read access to {@code estudiantes}. The student/guardian resolution is a single join owned by
 * {@link com.sigea.guardians.GuardianStudentRepository}, so this repository only exposes the
 * standard CRUD operations.
 */
public interface StudentRepository extends JpaRepository<Student, Long> {


    
}
