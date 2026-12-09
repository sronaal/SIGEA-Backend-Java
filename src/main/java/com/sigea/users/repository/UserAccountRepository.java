package com.sigea.users.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sigea.users.UserAccount;

/**
 * Read access to {@code usuarios}. The lookup by e-mail is case insensitive, so the account of
 * {@code Juan.Perez@Sigea.Local} is the same account of {@code juan.perez@sigea.local}.
 */
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    @Query("SELECT u FROM UserAccount u WHERE LOWER(u.correo) = LOWER(:correo)")
    Optional<UserAccount> findByCorreo(@Param("correo") String correo);

}
