package com.sigea.auth.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.auth.OtpChallenge;
import com.sigea.auth.OtpIssueOutcome;
import com.sigea.auth.OtpVerificationOutcome;
import com.sigea.auth.repository.OtpChallengeRepository;
import com.sigea.common.mail.OtpMailSender;
import com.sigea.guardians.ActiveGuardianRelationship;

/**
 * Owns the lifecycle of the one-time codes: generation, hashing, delivery, verification and
 * lockout.
 *
 * <p>Rules (specification §8.2): the code has six numeric digits generated with
 * {@link SecureRandom}, it lives five minutes, it allows at most five attempts, it is single use
 * and it is stored only as a hash. Issuing a new code invalidates the previous pending ones.
 *
 * <p>The resend cooldown is applied with a silent suppression: a request inside the cooldown
 * returns the same constant 202 as any other request and does not generate a new code, because a
 * 429 (or any other difference) would reveal whether the document has an active relationship.
 */
@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final char[] DIGITS = "0123456789".toCharArray();

    private final OtpChallengeRepository challengeRepository;
    private final OtpHasher otpHasher;
    private final OtpMailSender mailSender;
    private final SecureRandom random = new SecureRandom();
    private final int codeLength;
    private final int ttlSeconds;
    private final int maxAttempts;
    private final int resendCooldownSeconds;

    public OtpService(OtpChallengeRepository challengeRepository, OtpHasher otpHasher, OtpMailSender mailSender,
            @Value("${sigea.otp.length:6}") int codeLength,
            @Value("${sigea.otp.ttl-seconds:300}") int ttlSeconds,
            @Value("${sigea.otp.max-attempts:5}") int maxAttempts,
            @Value("${sigea.otp.resend-cooldown-seconds:60}") int resendCooldownSeconds) {
        this.challengeRepository = challengeRepository;
        this.otpHasher = otpHasher;
        this.mailSender = mailSender;
        this.codeLength = codeLength;
        this.ttlSeconds = ttlSeconds;
        this.maxAttempts = maxAttempts;
        this.resendCooldownSeconds = resendCooldownSeconds;
    }

    /**
     * Issues a code for the relationship: it invalidates the previous pending challenges, stores
     * the hash of the new code and hands the code to the mail transport. Inside the resend
     * cooldown nothing is generated and nothing is sent.
     */
    @Transactional
    public OtpIssueOutcome issue(ActiveGuardianRelationship relationship) {
        LocalDateTime now = LocalDateTime.now();
        List<OtpChallenge> challenges = challengeRepository
                .findByEstudianteIdAndAcudienteIdOrderByIdDesc(relationship.studentId(), relationship.guardianId());

        if (!challenges.isEmpty() && isInsideCooldown(challenges.get(0), now)) {
            return OtpIssueOutcome.SUPPRESSED_BY_COOLDOWN;
        }

        challenges.stream().filter(challenge -> !challenge.isConsumido()).forEach(OtpChallenge::invalidate);

        String code = generateCode();
        OtpChallenge challenge = new OtpChallenge(relationship.studentId(), relationship.guardianId(),
                otpHasher.hash(code), now.plusSeconds(ttlSeconds), now);
        challengeRepository.save(challenge);

        try {
            mailSender.send(relationship.contactEmail(), code);
        } catch (RuntimeException failure) {
            // The transport error may quote the recipient: only the exception type is logged.
            log.warn("The OTP could not be delivered ({}); the challenge was discarded",
                    failure.getClass().getSimpleName());
            challengeRepository.delete(challenge);
            return OtpIssueOutcome.DELIVERY_FAILED;
        }
        return OtpIssueOutcome.ISSUED;
    }

    /**
     * Verifies a code against the challenge in force. A wrong, expired, unknown or already used
     * code is reported as {@link OtpVerificationOutcome#INVALID}; the fifth failed attempt locks
     * the challenge with {@link OtpVerificationOutcome#LOCKED}.
     */
    @Transactional
    public OtpVerificationOutcome verify(ActiveGuardianRelationship relationship, String code) {
        List<OtpChallenge> challenges = challengeRepository
                .findByEstudianteIdAndAcudienteIdOrderByIdDesc(relationship.studentId(), relationship.guardianId());
        if (challenges.isEmpty()) {
            return OtpVerificationOutcome.INVALID;
        }

        OtpChallenge challenge = challenges.get(0);
        if (challenge.isConsumido() || challenge.getExpiraEn().isBefore(LocalDateTime.now())) {
            return OtpVerificationOutcome.INVALID;
        }
        if (challenge.getIntentos() >= maxAttempts) {
            return OtpVerificationOutcome.LOCKED;
        }
        if (!otpHasher.matches(code, challenge.getCodigoHash())) {
            challenge.registerFailedAttempt();
            challengeRepository.save(challenge);
            return challenge.getIntentos() >= maxAttempts ? OtpVerificationOutcome.LOCKED
                    : OtpVerificationOutcome.INVALID;
        }
        challenge.consume();
        challengeRepository.save(challenge);
        return OtpVerificationOutcome.SUCCESS;
    }

    private boolean isInsideCooldown(OtpChallenge latest, LocalDateTime now) {
        return latest.getCreadoEn() != null
                && latest.getCreadoEn().isAfter(now.minusSeconds(resendCooldownSeconds));
    }

    private String generateCode() {
        StringBuilder code = new StringBuilder(codeLength);
        for (int position = 0; position < codeLength; position++) {
            code.append(DIGITS[random.nextInt(DIGITS.length)]);
        }
        return code.toString();
    }

}
