package com.sigea.academic.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sigea.academic.AcademicGroup;

/** Read access to {@code grupos_academicos}: the degree/group/academic-year catalog. */
public interface AcademicGroupRepository extends JpaRepository<AcademicGroup, Long> {
}
