package com.sigea.auth.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sigea.auth.RefreshToken;

/**
 * Access to {@code refresh_tokens}. A token is looked up by its SHA-256 hash, the only value
 * stored; the raw token never reaches a query.
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

}
