package com.sigea.common.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * SMTP adapter of the {@link OtpMailSender} port. It is the default transport (used outside the
 * local and test profiles); the code and the contact address are never written to the logs.
 */
@Component
@ConditionalOnProperty(name = "sigea.mail.transport", havingValue = "smtp", matchIfMissing = true)
public class SmtpOtpMailSender implements OtpMailSender {

    static final String SUBJECT = "SIGEA - Código de acceso";

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpOtpMailSender(JavaMailSender mailSender, @Value("${sigea.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void send(String to, String code) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(SUBJECT);
        message.setText("Tu código de acceso es " + code + ". Vence en 5 minutos. "
                + "Si no lo solicitaste, ignora este correo.");
        mailSender.send(message);
    }

}
