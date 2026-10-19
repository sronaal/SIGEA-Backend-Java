package com.sigea.common.mail;

/**
 * Port of the OTP delivery. The domain never talks to a mail provider directly, so the flow can
 * be exercised without a network and the transport can be replaced per environment.
 *
 * <p>Implementations must never log the code nor the contact address.
 */
public interface OtpMailSender {

    /**
     * Delivers the one-time code to the contact address of the guardian.
     *
     * @param to the contact address of the guardian
     * @param code the one-time code, six digits
     */
    void send(String to, String code);

}
