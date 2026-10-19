package com.sigea.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * The password hashing of the application: BCrypt with a cost factor of 10. The encoder brings
 * its own salt per hash, so there is no salt column to manage.
 */
@Configuration
public class PasswordConfig {

    /** The cost factor of the BCrypt hashes. */
    public static final int BCRYPT_STRENGTH = 10;

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

}
