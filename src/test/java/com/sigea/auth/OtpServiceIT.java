package com.sigea.auth;

import com.sigea.auth.repository.OtpChallengeRepository;
import com.sigea.auth.service.OtpHasher;
import com.sigea.auth.service.OtpService;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.sigea.common.mail.RecordingOtpMailSender;
import com.sigea.guardians.ActiveGuardianRelationship;
import com.sigea.guardians.repository.GuardianRepository;
import com.sigea.guardians.repository.GuardianStudentRepository;
import com.sigea.students.DocumentType;
import com.sigea.students.repository.StudentRepository;
import com.sigea.support.AuthFixture;

/**
 * Slice B5a/B5b: the lifecycle of the one-time codes. The code is six digits, it is stored only
 * as a hash, a new code invalidates the previous one, an expired or consumed code never grants a
 * session and the fifth failed attempt locks the challenge.
 */
@SpringBootTest
class OtpServiceIT {

    @Autowired
    private OtpService otpService;

    @Autowired
    private OtpChallengeRepository challengeRepository;

    @Autowired
    private OtpHasher otpHasher;

    @Autowired
    private RecordingOtpMailSender mailSender;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private GuardianRepository guardianRepository;

    @Autowired
    private GuardianStudentRepository guardianStudentRepository;

    private ActiveGuardianRelationship relationship;

    @BeforeEach
    void setUp() {
        mailSender.clear();
        AuthFixture fixture = new AuthFixture(studentRepository, guardianRepository, guardianStudentRepository);
        AuthFixture.StudentFixture student = fixture.student(DocumentType.CEDULA_CIUDADANIA);
        AuthFixture.GuardianFixture guardian = fixture.guardian("María", "Pérez");
        fixture.link(student, guardian, true);
        relationship = new ActiveGuardianRelationship(student.student().getId(), guardian.guardian().getId(),
                guardian.correoContacto());
    }

    @Test
    void theIssuedCodeHasSixDigitsAndIsStoredOnlyAsHash() {
        otpService.issue(relationship);

        String code = mailSender.last().orElseThrow().code();
        assertThat(code).hasSize(6).matches("\\d{6}");

        List<OtpChallenge> challenges = challengeRepository
                .findByEstudianteIdAndAcudienteIdOrderByIdDesc(relationship.studentId(), relationship.guardianId());
        OtpChallenge challenge = challenges.get(0);
        assertThat(challenge.getCodigoHash()).hasSize(64).doesNotContain(code);
        assertThat(challenge.getIntentos()).isZero();
        assertThat(challenge.isConsumido()).isFalse();
        assertThat(challenge.getExpiraEn()).isAfter(LocalDateTime.now().plusSeconds(290));
    }

    @Test
    void theCodeIsDeliveredToTheContactOfTheGuardian() {
        otpService.issue(relationship);

        assertThat(mailSender.last().orElseThrow().to()).isEqualTo(relationship.contactEmail());
    }

    @Test
    void aNewCodeInvalidatesThePreviousPendingOne() {
        LocalDateTime longAgo = LocalDateTime.now().minusMinutes(10);
        OtpChallenge previous = challengeRepository.save(new OtpChallenge(relationship.studentId(),
                relationship.guardianId(), otpHasher.hash("111111"), longAgo.plusMinutes(5), longAgo));

        otpService.issue(relationship);

        OtpChallenge reloaded = challengeRepository.findById(previous.getId()).orElseThrow();
        assertThat(reloaded.isConsumido()).isTrue();
    }

    @Test
    void theCorrectCodeGrantsTheSessionAndIsConsumed() {
        otpService.issue(relationship);
        String code = mailSender.last().orElseThrow().code();

        assertThat(otpService.verify(relationship, code)).isEqualTo(OtpVerificationOutcome.SUCCESS);
        assertThat(otpService.verify(relationship, code)).isEqualTo(OtpVerificationOutcome.INVALID);
    }

    @Test
    void aWrongCodeIsRejectedAndCountsAnAttempt() {
        otpService.issue(relationship);

        assertThat(otpService.verify(relationship, "000000")).isEqualTo(OtpVerificationOutcome.INVALID);

        OtpChallenge challenge = currentChallenge();
        assertThat(challenge.getIntentos()).isEqualTo(1);
        assertThat(challenge.isConsumido()).isFalse();
    }

    @Test
    void theFifthFailedAttemptLocksTheChallenge() {
        otpService.issue(relationship);

        for (int attempt = 1; attempt <= 4; attempt++) {
            assertThat(otpService.verify(relationship, "000000")).isEqualTo(OtpVerificationOutcome.INVALID);
        }
        assertThat(otpService.verify(relationship, "000000")).isEqualTo(OtpVerificationOutcome.LOCKED);
        assertThat(currentChallenge().getIntentos()).isEqualTo(5);
    }

    @Test
    void aLockedChallengeDoesNotAcceptTheRightCode() {
        otpService.issue(relationship);
        String code = mailSender.last().orElseThrow().code();
        for (int attempt = 1; attempt <= 5; attempt++) {
            otpService.verify(relationship, "000000");
        }

        assertThat(otpService.verify(relationship, code)).isEqualTo(OtpVerificationOutcome.LOCKED);
    }

    @Test
    void anExpiredChallengeIsRejected() {
        LocalDateTime now = LocalDateTime.now();
        challengeRepository.save(new OtpChallenge(relationship.studentId(), relationship.guardianId(),
                otpHasher.hash("222222"), now.minusMinutes(1), now.minusMinutes(6)));

        assertThat(otpService.verify(relationship, "222222")).isEqualTo(OtpVerificationOutcome.INVALID);
    }

    @Test
    void aRequestInsideTheCooldownDoesNotGenerateANewCode() {
        otpService.issue(relationship);
        String firstCode = mailSender.last().orElseThrow().code();
        mailSender.clear();

        assertThat(otpService.issue(relationship)).isEqualTo(OtpIssueOutcome.SUPPRESSED_BY_COOLDOWN);
        assertThat(mailSender.sent()).isEmpty();

        assertThat(otpService.verify(relationship, firstCode)).isEqualTo(OtpVerificationOutcome.SUCCESS);
    }

    private OtpChallenge currentChallenge() {
        return challengeRepository.findByEstudianteIdAndAcudienteIdOrderByIdDesc(relationship.studentId(),
                relationship.guardianId()).get(0);
    }

}
