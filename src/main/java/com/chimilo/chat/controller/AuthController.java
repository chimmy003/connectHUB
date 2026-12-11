package com.chimilo.chat.controller;

import java.util.Locale;

import com.chimilo.chat.model.ApiModels.CsrfPayload;
import com.chimilo.chat.model.ApiModels.CompletePasswordResetRequest;
import com.chimilo.chat.model.ApiModels.ChangePasswordRequest;
import com.chimilo.chat.model.ApiModels.EmailRequest;
import com.chimilo.chat.model.ApiModels.LoginRequest;
import com.chimilo.chat.model.ApiModels.PasswordResetRequest;
import com.chimilo.chat.model.ApiModels.RegisterRequest;
import com.chimilo.chat.model.ApiModels.StatusResponse;
import com.chimilo.chat.model.ApiModels.UserProfile;
import com.chimilo.chat.model.ApiModels.VerificationRequest;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.service.AccountService;
import com.chimilo.chat.service.EmailVerificationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AccountService accounts;
    private final EmailVerificationService verification;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;
    private final SecurityContextLogoutHandler logoutHandler;

    public AuthController(AccountService accounts,
                          EmailVerificationService verification,
                          AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository,
                          CsrfTokenRepository csrfTokenRepository,
                          SecurityContextLogoutHandler logoutHandler) {
        this.accounts = accounts;
        this.verification = verification;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
        this.logoutHandler = logoutHandler;
    }

    @GetMapping("/csrf")
    public CsrfPayload csrf(CsrfToken csrfToken) {
        return new CsrfPayload(csrfToken.getHeaderName(), csrfToken.getToken());
    }

    @PostMapping("/auth/register")
    public ResponseEntity<StatusResponse> register(@Valid @RequestBody RegisterRequest request) {
        accounts.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new StatusResponse("Check your email for a verification link."));
    }

    @PostMapping("/auth/verify-email")
    public StatusResponse verifyEmail(@Valid @RequestBody VerificationRequest request) {
        verification.verify(request.token());
        return new StatusResponse("Email verified. You can now sign in.");
    }

    @PostMapping("/auth/resend-verification")
    public StatusResponse resendVerification(@Valid @RequestBody EmailRequest request) {
        verification.resend(request.email());
        return new StatusResponse("If an unverified account exists, a verification email has been sent.");
    }

    @PostMapping("/auth/request-password-reset")
    public StatusResponse requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        verification.requestPasswordReset(request.email());
        return new StatusResponse("If a verified account exists, a password reset email has been sent.");
    }

    @PostMapping("/auth/reset-password")
    public StatusResponse resetPassword(@Valid @RequestBody CompletePasswordResetRequest request) {
        verification.resetPassword(request.token(), request.password(), request.confirmPassword());
        return new StatusResponse("Password changed. You can now sign in.");
    }

    @PostMapping("/auth/change-password")
    public StatusResponse changePassword(
            @AuthenticationPrincipal UserAccount account,
            @Valid @RequestBody ChangePasswordRequest request) {
        accounts.changePassword(account, request);
        return new StatusResponse("Your password was changed.");
    }

    @PostMapping("/auth/login")
    public UserProfile login(@Valid @RequestBody LoginRequest request,
                             HttpServletRequest servletRequest,
                             HttpServletResponse servletResponse) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));
        } catch (DisabledException exception) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Verify your email address before signing in.");
        } catch (AuthenticationException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.");
        }

        servletRequest.getSession(true);
        servletRequest.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, servletRequest, servletResponse);
        csrfTokenRepository.saveToken(null, servletRequest, servletResponse);

        return toProfile((UserAccount) authentication.getPrincipal());
    }

    @GetMapping("/auth/me")
    public UserProfile currentUser(@AuthenticationPrincipal UserAccount account) {
        return toProfile(account);
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(Authentication authentication,
                                       HttpServletRequest request,
                                       HttpServletResponse response) {
        logoutHandler.logout(request, response, authentication);
        csrfTokenRepository.saveToken(null, request, response);
        return ResponseEntity.noContent().build();
    }

    private UserProfile toProfile(UserAccount account) {
        return new UserProfile(
                account.getId(),
                account.getFirstName(),
                account.getLastName(),
                account.getEmail(),
                account.getRole().name(),
                account.getProfilePictureKey() == null
                        ? null
                        : "/api/users/" + account.getId() + "/profile-picture",
                account.isEmailVerified(),
                account.getCreatedAt());
    }
}
