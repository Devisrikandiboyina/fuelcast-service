package org.enggis.fuelcast.service.service.impl;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.enggis.fuelcast.service.entity.MailEntity;
import org.enggis.fuelcast.service.repository.MailRepository;
import org.enggis.fuelcast.service.service.MailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class MailServiceImpl implements MailService {

    private final JavaMailSender mailSender;
    private final MailRepository mailRepository;
    private final TaskExecutor applicationTaskExecutor;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    @Override
    public void sendAsyncMail(String recipient, String subject, String htmlBody) {
        MailEntity logEntry = mailRepository.save(MailEntity.builder()
                .recipient(recipient)
                .subject(subject)
                .body(htmlBody)
                .status("QUEUED")
                .build());

        if (mailFrom == null || mailFrom.isBlank()) {
            log.info("Mail sender not configured; skipping SMTP send for {} ({})", recipient, subject);
            return;
        }

        applicationTaskExecutor.execute(() -> {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true);
                helper.setFrom(mailFrom);
                helper.setTo(recipient);
                helper.setSubject(subject);
                helper.setText(htmlBody, true);
                mailSender.send(message);
                logEntry.setStatus("SENT");
                mailRepository.save(logEntry);
            } catch (Exception ex) {
                log.warn("Failed sending email to {}: {}", recipient, ex.getMessage());
                logEntry.setStatus("FAILED");
                mailRepository.save(logEntry);
            }
        });
    }

    @Override
    public void sendActivationEmail(String recipient, String fullName, String activationToken) {
        String html = """
                <html><body>
                <h2>Welcome to FuelCast, %s</h2>
                <p>Your account has been created. Use the activation token below to set your password and activate your account:</p>
                <p><strong>%s</strong></p>
                </body></html>
                """.formatted(fullName, activationToken);
        sendAsyncMail(recipient, "FuelCast Account Activation", html);
    }

    @Override
    public void sendOtpEmail(String recipient, String fullName, String otp) {
        String html = """
                <html><body>
                <h2>FuelCast Password Reset</h2>
                <p>Hello %s, your one-time password (OTP) is:</p>
                <p><strong>%s</strong></p>
                <p>This OTP expires in 15 minutes.</p>
                </body></html>
                """.formatted(fullName, otp);
        sendAsyncMail(recipient, "FuelCast Password Reset OTP", html);
    }
}

