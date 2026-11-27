package com.sigea.academic.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sigea.academic.TeacherAssignment;

/** Read access to {@code asignaciones_docentes}: the teaching assignments of a group/subject. */
public interface TeacherAssignmentRepository extends JpaRepository<TeacherAssignment, Long> {
}
