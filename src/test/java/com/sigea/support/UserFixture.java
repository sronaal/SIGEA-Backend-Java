package com.sigea.support;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.security.crypto.password.PasswordEncoder;

import com.sigea.students.Student;
import com.sigea.users.UserAccount;
import com.sigea.users.repository.UserAccountRepository;
import com.sigea.users.UserRole;
import com.sigea.users.UserStatus;

/**
 * Account fixtures (student and teacher) for the integration tests. It never depends on the local
 * seed: every test declares exactly the accounts its assertions need, with a known password.
 *
 * <p>Isolation contract: the test datasource is one shared {@code jdbc:tc} schema reused by every
 * Spring context, so every account carries a run-unique e-mail: {@code usuarios.correo} is
 * globally unique.
 */
public class UserFixture {

    /** The password of every fixture account. */
    public static final String PASSWORD = "Sigea#2026";

    public record AccountFixture(UserAccount user, String correo, String password) {
    }

    private static final String RUN_TOKEN = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    private static final AtomicLong SEQUENCE = new AtomicLong();

    private final UserAccountRepository repository;
    private final PasswordEncoder passwordEncoder;

    public UserFixture(UserAccountRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    public AccountFixture student(Student student) {
        return account(UserRole.ESTUDIANTE, UserStatus.ACTIVO, student);
    }

    public AccountFixture teacher() {
        return account(UserRole.PROFESOR, UserStatus.ACTIVO, null);
    }

    /** A teacher whose own name is stored in {@code usuarios}, not in a student record. */
    public AccountFixture teacher(String nombres, String apellidos) {
        return account(UserRole.PROFESOR, UserStatus.ACTIVO, null, nombres, apellidos);
    }

    public AccountFixture account(UserRole rol, UserStatus estado, Student student) {
        return account(rol, estado, student, null, null);
    }

    private AccountFixture account(UserRole rol, UserStatus estado, Student student, String nombres,
            String apellidos) {
        String correo = "user-" + RUN_TOKEN + "-" + SEQUENCE.incrementAndGet() + "@example.com";
        UserAccount user = repository.save(new UserAccount(correo, passwordEncoder.encode(PASSWORD), rol, estado,
                nombres, apellidos, student));
        return new AccountFixture(user, correo, PASSWORD);
    }

}
