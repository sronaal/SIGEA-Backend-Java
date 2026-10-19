package com.sigea.common.mail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Development transport: instead of talking to an SMTP server, the code is written to a file under
 * the build directory so the local flow can be completed. It is only active when
 * {@code sigea.mail.transport} is {@code local}; production and the test profile never use it.
 * Neither the code nor the contact address reaches the logs.
 */
@Component
@ConditionalOnProperty(name = "sigea.mail.transport", havingValue = "local")
public class LocalOtpMailSender implements OtpMailSender {

    private static final Logger log = LoggerFactory.getLogger(LocalOtpMailSender.class);
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Path outputDirectory;

    public LocalOtpMailSender(
            @Value("${sigea.mail.local-output-directory:target/local-otp}") String outputDirectory) {
        this.outputDirectory = Path.of(outputDirectory);
    }

    @Override
    public void send(String to, String code) {
        try {
            Files.createDirectories(outputDirectory);
            Path file = outputDirectory.resolve("otp-" + LocalDateTime.now().format(STAMP) + "-"
                    + UUID.randomUUID().toString().substring(0, 8) + ".txt");
            Files.writeString(file, code + System.lineSeparator(), StandardCharsets.UTF_8);
            log.info("Local OTP written to {}", file.toAbsolutePath());
        } catch (IOException failure) {
            throw new IllegalStateException("The local OTP file could not be written", failure);
        }
    }

}
