package com.sigea.academic;

import org.springframework.data.jpa.repository.JpaRepository;

/** Read access to {@code grupos_academicos}: the degree/group/academic-year catalog. */
public interface AcademicGroupRepository extends JpaRepository<AcademicGroup, Long> {
}
