package com.sigea.academic;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Read access to {@code matriculas}: the student/group/period enrollments. The active enrollment
 * and the academic metrics are resolved by the read-model with native SQL, so this repository
 * only exposes the standard CRUD operations.
 */
public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
}
