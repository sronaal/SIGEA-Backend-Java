package com.sigea.academic;

import org.springframework.data.jpa.repository.JpaRepository;

/** Read access to {@code asignaciones_docentes}: the teaching assignments of a group/subject. */
public interface TeacherAssignmentRepository extends JpaRepository<TeacherAssignment, Long> {
}
