package com.sigea;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/**
 * The application is a stateless resource server: the accounts are verified by the login service
 * and the sessions travel as bearer tokens. The default in-memory user of Boot is excluded, so no
 * generated password is ever printed and no inert account exists.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class SigeaApplication {

    public static void main(String[] args) {
        SpringApplication.run(SigeaApplication.class, args);
    }

}
