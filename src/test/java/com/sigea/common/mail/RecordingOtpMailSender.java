package com.sigea.common.mail;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Component;

/**
 * Test double of the {@link OtpMailSender} port. It captures the recipient and the code so the
 * integration tests can complete the OTP flow without a network, and it is the only mail
 * transport in the test context ({@code sigea.mail.transport=test}).
 */
@Component
public class RecordingOtpMailSender implements OtpMailSender {

    /** A captured delivery. */
    public record Sent(String to, String code) {
    }

    private final List<Sent> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(String to, String code) {
        sent.add(new Sent(to, code));
    }

    /** Every delivery captured so far, oldest first. */
    public List<Sent> sent() {
        return List.copyOf(sent);
    }

    /** The last captured delivery, if any. */
    public Optional<Sent> last() {
        return sent.stream().reduce((first, second) -> second);
    }

    /** Forgets the captured deliveries. */
    public void clear() {
        sent.clear();
    }

}
