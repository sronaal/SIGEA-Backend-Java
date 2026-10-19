package com.sigea.guardians;

import org.springframework.data.jpa.repository.JpaRepository;

/** Read access to {@code acudientes}: the guardians that may request a guardian-access session. */
public interface GuardianRepository extends JpaRepository<Guardian, Long> {
}
