package com.sigea.auth.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sigea.auth.OtpChallenge;

/**
 * Read and write access to {@code codigos_otp}: the OTP challenges bound to a student/guardian
 * pair. Only the hash of the code is stored.
 */
public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, Long> {

    /**
     * Every challenge of the pair, newest first. The head of the list is the challenge in force;
     * the rest are either consumed or invalidated by a later issue.
     */
    List<OtpChallenge> findByEstudianteIdAndAcudienteIdOrderByIdDesc(Long estudianteId, Long acudienteId);

}
