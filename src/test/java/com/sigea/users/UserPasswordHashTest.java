package com.sigea.users;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Pins the credentials of the local seed. The hash embedded in
 * {@code db/seed/V901__semilla_cuentas_usuarios.sql} must keep verifying {@code Sigea#2026}
 * with a BCrypt encoder of cost 10, and must reject any other password.
 *
 * <p>The hash is read from the seed file itself, so the test fails as soon as the file and the
 * documented password drift apart.
 */
class UserPasswordHashTest {

    private static final String SEED_RESOURCE = "db/seed/V901__semilla_cuentas_usuarios.sql";
    private static final String SEED_PASSWORD = "Sigea#2026";
    private static final Pattern BCRYPT_HASH = Pattern.compile("\\$2a\\$10\\$[./A-Za-z0-9]{53}");

    @Test
    void theSeedHashVerifiesTheDocumentedPassword() throws IOException {
        String hash = seedHash();

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(10);

        assertThat(encoder.matches(SEED_PASSWORD, hash)).isTrue();
        assertThat(encoder.matches("otra-clave", hash)).isFalse();
    }

    @Test
    void everyHashOfTheSeedIsAValidBcryptHashOfCostTen() throws IOException {
        String seed = readSeed();

        Matcher matcher = BCRYPT_HASH.matcher(seed);
        int found = 0;
        while (matcher.find()) {
            found++;
        }

        assertThat(found).isEqualTo(2);
    }

    private String seedHash() throws IOException {
        Matcher matcher = BCRYPT_HASH.matcher(readSeed());
        assertThat(matcher.find()).as("the seed contains a BCrypt hash").isTrue();
        return matcher.group();
    }

    private String readSeed() throws IOException {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(SEED_RESOURCE)) {
            assertThat(stream).as("seed %s", SEED_RESOURCE).isNotNull();
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

}
