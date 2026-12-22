package com.spring.memory.service;

import com.spring.memory.dto.MessageResponseDTO;
import com.spring.memory.dto.user.ResetPasswordRequestDTO;
import com.spring.memory.entity.PasswordResetToken;
import com.spring.memory.entity.User;
import com.spring.memory.exception.BadRequestException;
import com.spring.memory.exception.InvalidTokenException;
import com.spring.memory.repository.PasswordResetTokenRepository;
import com.spring.memory.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

@Service
public class PasswordResetService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String GENERIC_FORGOT_MESSAGE =
            "If an account with that email exists, password reset instructions have been sent";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final PasswordResetNotifier notifier;
    private final long resetTokenDurationMs;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            RefreshTokenService refreshTokenService,
            PasswordResetNotifier notifier,
            @Value("${app.password-reset.expiration-ms:900000}") long resetTokenDurationMs) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.notifier = notifier;
        this.resetTokenDurationMs = resetTokenDurationMs;
    }

    @Transactional
    public MessageResponseDTO requestPasswordReset(String rawEmail) {
        String email = rawEmail == null ? "" : rawEmail.trim();
        Optional<User> userOpt = userRepository.findByEmailIgnoreCase(email);

        if (userOpt.isPresent()) {
            User user = userOpt.get();
            tokenRepository.deleteByUser(user);

            String rawToken = generateRawToken();
            Instant now = Instant.now();
            PasswordResetToken resetToken = PasswordResetToken.builder()
                    .tokenHash(sha256Hex(rawToken))
                    .user(user)
                    .createdAt(now)
                    .expiryDate(now.plusMillis(resetTokenDurationMs))
                    .used(false)
                    .build();

            tokenRepository.save(resetToken);
            notifier.sendResetToken(user.getEmail(), rawToken);
        }

        // Always return the same response to avoid revealing whether an email is registered
        return new MessageResponseDTO(GENERIC_FORGOT_MESSAGE);
    }

    @Transactional
    public MessageResponseDTO resetPassword(ResetPasswordRequestDTO req) {
        String tokenHash = sha256Hex(req.getToken().trim());
        PasswordResetToken resetToken = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidTokenException("Invalid password reset token"));

        if (resetToken.isUsed()) {
            throw new InvalidTokenException("Password reset token has already been used");
        }

        if (resetToken.getExpiryDate().isBefore(Instant.now())) {
            tokenRepository.delete(resetToken);
            throw new InvalidTokenException("Password reset token has expired");
        }

        User user = resetToken.getUser();
        if (passwordEncoder.matches(req.getNewPassword(), user.getPassword())) {
            throw new BadRequestException("New password must be different from current password");
        }

        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        resetToken.setUsed(true);
        tokenRepository.save(resetToken);

        // Invalidate existing sessions so compromised refresh tokens cannot be reused
        refreshTokenService.deleteByUser(user);

        return new MessageResponseDTO("Password has been reset successfully. Please log in again.");
    }

    private String generateRawToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to hash token", e);
        }
    }
}
