package com.sigea.auth.service;



import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

/**
 * Unit test of the in-memory brute force guard: the counter is per account, the window slides and
 * a successful login resets it.
 */
class LoginAttemptServiceTest {

    private static final Instant START = Instant.parse("2026-10-19T12:00:00Z");

    @Test
    void anAccountWithoutFailuresIsNotBlocked() {
        LoginAttemptService service = new LoginAttemptService(5, 900, clock(START));

        assertThat(service.isBlocked("correo")).isFalse();
        assertThat(service.failureCount("correo")).isZero();
    }

    @Test
    void theAccountIsBlockedOnceTheMaximumIsReached() {
        LoginAttemptService service = new LoginAttemptService(5, 900, clock(START));

        for (int attempt = 1; attempt <= 5; attempt++) {
            service.recordFailure("correo");
            assertThat(service.isBlocked("correo")).as("attempt %s", attempt).isEqualTo(attempt == 5);
        }
    }

    @Test
    void theCounterIsPerAccount() {
        LoginAttemptService service = new LoginAttemptService(5, 900, clock(START));

        service.recordFailure("uno");
        service.recordFailure("uno");

        assertThat(service.failureCount("uno")).isEqualTo(2);
        assertThat(service.failureCount("otro")).isZero();
    }

    @Test
    void theFailuresOutsideTheWindowAreForgotten() {
        MutableClock clock = new MutableClock(START);
        LoginAttemptService service = new LoginAttemptService(5, 900, clock);

        service.recordFailure("correo");
        service.recordFailure("correo");
        clock.advance(901);

        assertThat(service.failureCount("correo")).isZero();
        assertThat(service.isBlocked("correo")).isFalse();
    }

    @Test
    void aSuccessfulLoginResetsTheCounter() {
        LoginAttemptService service = new LoginAttemptService(5, 900, clock(START));

        service.recordFailure("correo");
        service.recordFailure("correo");
        service.reset("correo");

        assertThat(service.failureCount("correo")).isZero();
        assertThat(service.isBlocked("correo")).isFalse();
    }

    private Clock clock(Instant instant) {
        return Clock.fixed(instant, ZoneOffset.UTC);
    }

    /** A clock the test can move forward. */
    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(long seconds) {
            instant = instant.plusSeconds(seconds);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

}
