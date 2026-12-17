package org.enggis.fuelcast.service.service;

public interface MailService {
    void sendAsyncMail(String recipient, String subject, String htmlBody);
    void sendActivationEmail(String recipient, String fullName, String activationToken);
    void sendOtpEmail(String recipient, String fullName, String otp);
}

