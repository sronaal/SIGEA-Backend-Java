package com.sigea.guardians.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sigea.guardians.Guardian;

/** Read access to {@code acudientes}: the guardians that may request a guardian-access session. */
public interface GuardianRepository extends JpaRepository<Guardian, Long> {
}
