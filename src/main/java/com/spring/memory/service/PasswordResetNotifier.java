package com.spring.memory.service;

/**
 * Delivers password reset instructions to a user.
 * Replace the default logging implementation with an email provider (e.g., SMTP, SES, Resend) in production.
 */
public interface PasswordResetNotifier {
    void sendResetToken(String email, String rawToken);
}
