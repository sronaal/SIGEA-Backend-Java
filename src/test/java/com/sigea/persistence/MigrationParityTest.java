package com.sigea.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * Guard for the dual-tree migration design: {@code db/migration} (MySQL, local and tests) and
 * {@code db/migration-postgres} (PostgreSQL, production) must advance together.
 *
 * <p>{@link PostgresSchemaIT} proves the PostgreSQL tree produces a valid schema; this test
 * proves it stays in step with MySQL. Without it, a migration added to one tree and forgotten in
 * the other is invisible until a deployment fails.
 *
 * <p>Versions are compared, not file names: {@code V7} is named differently in each tree and that
 * is harmless, because Flyway keys on the version.
 */
class MigrationParityTest {

    private static final String MYSQL_TREE = "db/migration";
    private static final String POSTGRES_TREE = "db/migration-postgres";
    private static final Pattern MIGRATION = Pattern.compile("V(\\d+)__.*\\.sql");

    @Test
    void bothTreesDeclareTheSameVersions() throws IOException, URISyntaxException {
        assertThat(distinctVersions(POSTGRES_TREE))
                .as("PostgreSQL tree must cover exactly the MySQL versions")
                .containsExactlyElementsOf(distinctVersions(MYSQL_TREE));
    }

    @Test
    void aVersionIsNotDuplicatedWithinATree() throws IOException, URISyntaxException {
        assertThat(allVersions(MYSQL_TREE)).doesNotHaveDuplicates();
        assertThat(allVersions(POSTGRES_TREE)).doesNotHaveDuplicates();
    }

    /**
     * A broken resource lookup would yield an empty list and make the parity assertion vacuously
     * true, so pin that both trees are actually read.
     */
    @Test
    void bothTreesAreFoundOnTheClasspath() throws IOException, URISyntaxException {
        assertThat(distinctVersions(MYSQL_TREE)).isNotEmpty();
        assertThat(distinctVersions(POSTGRES_TREE)).isNotEmpty();
    }

    private static List<Integer> distinctVersions(String classpathDir)
            throws IOException, URISyntaxException {
        return List.copyOf(new TreeSet<>(allVersions(classpathDir)));
    }

    private static List<Integer> allVersions(String classpathDir)
            throws IOException, URISyntaxException {
        return migrationFilenames(classpathDir).stream().map(MigrationParityTest::version).toList();
    }

    private static List<String> migrationFilenames(String classpathDir)
            throws IOException, URISyntaxException {
        var url = MigrationParityTest.class.getResource("/" + classpathDir);
        if (url == null) {
            throw new AssertionError("Missing migration directory on the test classpath: " + classpathDir);
        }
        try (var files = Files.list(Path.of(url.toURI()))) {
            return files.map(path -> path.getFileName().toString())
                    .filter(name -> MIGRATION.matcher(name).matches())
                    .sorted()
                    .toList();
        }
    }

    private static Integer version(String filename) {
        Matcher matcher = MIGRATION.matcher(filename);
        if (!matcher.matches()) {
            throw new AssertionError("Not a versioned Flyway migration: " + filename);
        }
        return Integer.parseInt(matcher.group(1));
    }
}
