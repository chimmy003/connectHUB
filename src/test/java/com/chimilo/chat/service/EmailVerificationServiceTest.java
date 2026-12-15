package com.chimilo.chat.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;

import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.UserAccountRepository;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class EmailVerificationServiceTest {
    private UserAccountRepository users;
    private PasswordEncoder passwordEncoder;
    private ObjectProvider<JavaMailSender> mailSenders;
    private EmailVerificationService service;
    private MockRestServiceServer resendServer;
    private RestClient resendClient;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        users = mock(UserAccountRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        mailSenders = mock(ObjectProvider.class);
        RestClient.Builder resendBuilder = RestClient.builder();
        resendServer = MockRestServiceServer.bindTo(resendBuilder).build();
        resendClient = resendBuilder.baseUrl("https://api.resend.com").build();
        service = new EmailVerificationService(
                users, mailSenders, "noreply@example.test", "http://localhost:8080", "smtp.example.test",
                "sender@example.test", "smtp-app-password", "", resendClient,
                passwordEncoder);
    }

    @Test
    void verificationFailsClearlyWhenGmailCredentialsAreMissing() {
        EmailVerificationService unconfiguredService = new EmailVerificationService(
                users, mailSenders, "noreply@example.test", "http://localhost:8080", "smtp.gmail.com",
                "", "", "", resendClient, passwordEncoder);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> unconfiguredService.sendVerification(
                        new UserAccount("Asha", "Musa", "asha@example.test", "encoded-password")));

        assertEquals(503, exception.getStatusCode().value());
        assertTrue(exception.getReason().contains("SPRING_MAIL_USERNAME"));
        verifyNoInteractions(mailSenders);
    }

    @Test
    void verificationUsesResendHttpsApiWhenApiKeyIsConfigured() throws Exception {
        EmailVerificationService resendService = new EmailVerificationService(
                users, mailSenders, "connectHUB <verify@example.test>", "https://connecthub.example.test",
                "smtp.gmail.com", "", "", "re_test-key", resendClient, passwordEncoder);
        UserAccount account = new UserAccount("Asha", "Musa", "asha@example.test", "encoded-password");
        when(users.save(account)).thenReturn(account);
        resendServer.expect(requestTo("https://api.resend.com/emails"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer re_test-key"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.from").value("connectHUB <verify@example.test>"))
                .andExpect(jsonPath("$.to[0]").value("asha@example.test"))
                .andExpect(jsonPath("$.subject").value("Verify your connectHUB email"))
                .andExpect(jsonPath("$.text").value(containsString("https://connecthub.example.test/?verify=")))
                .andRespond(withSuccess("{\"id\":\"email-id\"}", MediaType.APPLICATION_JSON));

        resendService.sendVerification(account);

        resendServer.verify();
        assertTrue(account.getVerificationExpiresAt().isAfter(Instant.now()));
        verify(users).save(account);
        verifyNoInteractions(mailSenders);
    }

    @Test
    void resendApiFailureIsReportedAsAnEmailDeliveryFailure() {
        EmailVerificationService resendService = new EmailVerificationService(
                users, mailSenders, "connectHUB <verify@example.test>", "https://connecthub.example.test",
                "smtp.gmail.com", "", "", "re_test-key", resendClient, passwordEncoder);
        UserAccount account = new UserAccount("Asha", "Musa", "asha@example.test", "encoded-password");
        when(users.save(account)).thenReturn(account);
        resendServer.expect(requestTo("https://api.resend.com/emails"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"sender domain is not verified\"}"));

        assertThrows(MailSendException.class, () -> resendService.sendVerification(account));

        resendServer.verify();
    }

    @Test
    void resetRequestEmailsVerifiedAccountWithHashedSingleUseToken() throws Exception {
        UserAccount account = new UserAccount("Asha", "Musa", "asha@example.test", "old-hash");
        setField(account, "emailVerified", true);
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(users.findByEmailIgnoreCase(account.getEmail())).thenReturn(Optional.of(account));
        when(mailSenders.getIfAvailable()).thenReturn(mailSender);
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);

        service.requestPasswordReset(account.getEmail());

        verify(mailSender).send(message.capture());
        String text = message.getValue().getText();
        assertNotNull(text);
        String resetUrl = text.lines()
                .filter(line -> line.contains("?reset="))
                .findFirst()
                .orElseThrow();
        String rawToken = resetUrl.substring(resetUrl.indexOf("?reset=") + "?reset=".length());
        assertFalse(rawToken.isBlank());
        assertNotEquals(rawToken, account.getPasswordResetTokenHash());
        assertTrue(account.getPasswordResetExpiresAt().isAfter(Instant.now()));
        verify(users).save(account);
    }

    @Test
    void successfulPasswordResetChangesPasswordAndConsumesToken() throws Exception {
        String token = "one-time-reset-token";
        String newPassword = "a-long-new-password";
        UserAccount account = new UserAccount("Asha", "Musa", "asha@example.test", "old-hash");
        account.setPasswordReset(hash(token), Instant.now().plus(1, ChronoUnit.HOURS));
        when(users.findByPasswordResetTokenHash(hash(token))).thenReturn(Optional.of(account));
        when(passwordEncoder.encode(newPassword)).thenReturn("new-hash");

        service.resetPassword(token, newPassword, newPassword);

        assertEquals("new-hash", account.getPassword());
        assertNull(account.getPasswordResetTokenHash());
        assertNull(account.getPasswordResetExpiresAt());
        verify(users).save(account);
    }

    @Test
    void expiredPasswordResetTokenIsRejected() throws Exception {
        String token = "expired-reset-token";
        UserAccount account = new UserAccount("Asha", "Musa", "asha@example.test", "old-hash");
        account.setPasswordReset(hash(token), Instant.now().minus(1, ChronoUnit.SECONDS));
        when(users.findByPasswordResetTokenHash(hash(token))).thenReturn(Optional.of(account));

        assertThrows(ResponseStatusException.class,
                () -> service.resetPassword(token, "a-long-new-password", "a-long-new-password"));

        verifyNoInteractions(passwordEncoder);
    }

    private String hash(String token) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    private void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
