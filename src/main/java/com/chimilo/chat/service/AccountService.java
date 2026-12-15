package com.chimilo.chat.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.chimilo.chat.model.ApiModels.ChangePasswordRequest;
import com.chimilo.chat.model.ApiModels.RegisterRequest;
import com.chimilo.chat.model.Role;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.UserAccountRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {
    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService verificationService;
    private final String adminEmail;

    public AccountService(UserAccountRepository users,
                          PasswordEncoder passwordEncoder,
                          EmailVerificationService verificationService,
                          @Value("${app.admin-email}") String adminEmail) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.verificationService = verificationService;
        this.adminEmail = adminEmail;
    }

    @Transactional
    public void register(RegisterRequest request) {
        if (!request.password().equals(request.confirmPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match.");
        }
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes.");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with that email already exists.");
        }

        UserAccount user = new UserAccount(
                request.firstName().trim(),
                request.lastName().trim(),
                email,
                passwordEncoder.encode(request.password()));
        if (email.equalsIgnoreCase(adminEmail)) {
            user.promoteToAdmin();
        }

        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "An account with that email already exists.");
        }
        verificationService.sendVerification(user);
    }

    @Transactional
    public void changePassword(UserAccount authenticatedUser, ChangePasswordRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match.");
        }
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes.");
        }

        UserAccount user = users.findById(authenticatedUser.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Please sign in again."));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Choose a password different from your current password.");
        }

        user.updatePassword(passwordEncoder.encode(request.newPassword()));
        users.saveAndFlush(user);
    }
}
