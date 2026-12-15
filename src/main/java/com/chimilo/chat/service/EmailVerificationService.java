package com.chimilo.chat.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Base64;

import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.UserAccountRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.MailSendException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EmailVerificationService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserAccountRepository users;
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final String senderAddress;
    private final String baseUrl;
    private final String smtpHost;
    private final String smtpUsername;
    private final String smtpPassword;
    private final String resendApiKey;
    private final RestClient resendClient;
    private final PasswordEncoder passwordEncoder;

    public EmailVerificationService(
            UserAccountRepository users,
            ObjectProvider<JavaMailSender> mailSenders,
            @Value("${app.mail.from}") String senderAddress,
            @Value("${app.base-url}") String baseUrl,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${spring.mail.username:}") String smtpUsername,
            @Value("${spring.mail.password:}") String smtpPassword,
            @Value("${app.mail.resend.api-key:}") String resendApiKey,
            RestClient resendClient,
            PasswordEncoder passwordEncoder) {
        this.users = users;
        this.mailSenders = mailSenders;
        this.senderAddress = senderAddress;
        this.baseUrl = baseUrl;
        this.smtpHost = smtpHost;
        this.smtpUsername = smtpUsername;
        this.smtpPassword = smtpPassword;
        this.resendApiKey = resendApiKey;
        this.resendClient = resendClient;
        this.passwordEncoder = passwordEncoder;
    }

    public void sendVerification(UserAccount user) {
        ensureMailConfigured();

        byte[] randomBytes = new byte[32];
        RANDOM.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        user.setVerification(hash(token), Instant.now().plus(24, ChronoUnit.HOURS));
        users.save(user);

        String verificationUrl = baseUrl + "/?verify=" + token;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(senderAddress);
        message.setTo(user.getEmail());
        message.setSubject("Verify your connectHUB email");
        message.setText("Hello " + user.getFirstName() + ",\n\n"
                + "Verify your email address to activate your connectHUB account:\n"
                + verificationUrl + "\n\n"
                + "This link expires in 24 hours. If you did not create this account, ignore this email.");
        sendEmail(message);
    }

    public void verify(String token) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification link is invalid or expired.");
        }

        Optional<UserAccount> account = users.findByVerificationTokenHash(hash(token));
        UserAccount user = account
                .filter(candidate -> candidate.getVerificationExpiresAt() != null
                        && candidate.getVerificationExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Verification link is invalid or expired."));
        user.verifyEmail();
        users.save(user);
    }

    public void resend(String email) {
        users.findByEmailIgnoreCase(email.trim())
                .filter(user -> !user.isEmailVerified())
                .ifPresent(this::sendVerification);
    }

    @Transactional
    public void requestPasswordReset(String email) {
        users.findByEmailIgnoreCase(email.trim())
                .filter(UserAccount::isEmailVerified)
                .ifPresent(this::sendPasswordReset);
    }

    @Transactional
    public void resetPassword(String token, String password, String confirmPassword) {
        if (password == null || !password.equals(confirmPassword)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes.");
        }
        if (token == null || token.isBlank()) {
            throw invalidResetToken();
        }

        UserAccount user = users.findByPasswordResetTokenHash(hash(token))
                .filter(account -> account.getPasswordResetExpiresAt() != null
                        && account.getPasswordResetExpiresAt().isAfter(Instant.now()))
                .orElseThrow(this::invalidResetToken);
        user.updatePassword(passwordEncoder.encode(password));
        users.save(user);
    }

    private void sendPasswordReset(UserAccount user) {
        ensureMailConfigured();

        byte[] randomBytes = new byte[32];
        RANDOM.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        user.setPasswordReset(hash(token), Instant.now().plus(1, ChronoUnit.HOURS));
        users.save(user);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(senderAddress);
        message.setTo(user.getEmail());
        message.setSubject("Reset your connectHUB password");
        message.setText("Hello " + user.getFirstName() + ",\n\n"
                + "Use this link to choose a new password for your connectHUB account:\n"
                + baseUrl + "/?reset=" + token + "\n\n"
                + "This link expires in one hour and can only be used once. "
                + "If you did not request a password reset, ignore this email.");
        sendEmail(message);
    }

    private void ensureMailConfigured() {
        if (resendApiKey.isBlank()) {
            requireMailSender();
        }
    }

    private void sendEmail(SimpleMailMessage message) {
        if (resendApiKey.isBlank()) {
            requireMailSender().send(message);
            return;
        }

        ResendEmailRequest request = new ResendEmailRequest(
                message.getFrom(),
                List.of(message.getTo()),
                message.getSubject(),
                message.getText());
        try {
            resendClient.post()
                    .uri("/emails")
                    .header("Authorization", "Bearer " + resendApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            throw new MailSendException("The email could not be sent via Resend.", exception);
        }
    }

    private JavaMailSender requireMailSender() {
        if (smtpHost.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SMTP is not configured. Set SPRING_MAIL_HOST.");
        }
        if (smtpUsername.isBlank() || smtpPassword.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Gmail SMTP credentials are missing. Set SPRING_MAIL_USERNAME and SPRING_MAIL_PASSWORD.");
        }
        JavaMailSender mailSender = mailSenders.getIfAvailable();
        if (mailSender == null) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SMTP mail service is unavailable. Check the Spring Mail configuration.");
        }
        return mailSender;
    }

    private record ResendEmailRequest(String from, List<String> to, String subject, String text) {
    }

    private ResponseStatusException invalidResetToken() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Password reset link is invalid or expired.");
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }
}
