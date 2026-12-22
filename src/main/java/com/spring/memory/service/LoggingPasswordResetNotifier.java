package com.spring.memory.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LoggingPasswordResetNotifier implements PasswordResetNotifier {
    private static final Logger log = LoggerFactory.getLogger(LoggingPasswordResetNotifier.class);

    @Override
    public void sendResetToken(String email, String rawToken) {
        log.info("Password reset token generated for {} (configure an email provider for delivery)", email);
        log.debug("[DEV ONLY] Password reset token for {}: {}", email, rawToken);
    }
}
