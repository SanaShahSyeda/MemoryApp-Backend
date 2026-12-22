package com.spring.memory.service;

import com.spring.memory.dto.MessageResponseDTO;
import com.spring.memory.dto.user.ResetPasswordRequestDTO;
import com.spring.memory.entity.PasswordResetToken;
import com.spring.memory.entity.User;
import com.spring.memory.exception.BadRequestException;
import com.spring.memory.exception.InvalidTokenException;
import com.spring.memory.repository.PasswordResetTokenRepository;
import com.spring.memory.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordResetTokenRepository tokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private PasswordResetNotifier notifier;

    private PasswordResetService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(
                userRepository,
                tokenRepository,
                passwordEncoder,
                refreshTokenService,
                notifier,
                900_000L
        );
        user = User.builder()
                .id(1)
                .email("user@example.com")
                .password("encoded-old")
                .build();
    }

    @Test
    void requestPasswordReset_existingUser_savesHashedTokenAndNotifies() {
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        MessageResponseDTO res = service.requestPasswordReset("  user@example.com ");

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        ArgumentCaptor<String> rawTokenCaptor = ArgumentCaptor.forClass(String.class);

        verify(tokenRepository).deleteByUser(user);
        verify(tokenRepository).save(tokenCaptor.capture());
        verify(notifier).sendResetToken(eq("user@example.com"), rawTokenCaptor.capture());

        String rawToken = rawTokenCaptor.getValue();
        PasswordResetToken saved = tokenCaptor.getValue();
        assertNotEquals(rawToken, saved.getTokenHash());
        assertEquals(PasswordResetService.sha256Hex(rawToken), saved.getTokenHash());
        assertFalse(saved.isUsed());
        assertTrue(saved.getExpiryDate().isAfter(Instant.now()));
        assertNotNull(res.getMessage());
    }

    @Test
    void requestPasswordReset_unknownEmail_returnsSameGenericMessageWithoutCreatingToken() {
        when(userRepository.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        MessageResponseDTO unknownRes = service.requestPasswordReset("unknown@example.com");
        MessageResponseDTO knownRes = service.requestPasswordReset("user@example.com");

        assertEquals(knownRes.getMessage(), unknownRes.getMessage());
        verify(tokenRepository, times(1)).save(any());
        verify(notifier, times(1)).sendResetToken(any(), any());
    }

    @Test
    void resetPassword_validToken_updatesPasswordMarksUsedAndRevokesSessions() {
        String rawToken = "valid-raw-token";
        PasswordResetToken stored = PasswordResetToken.builder()
                .id(5L)
                .tokenHash(PasswordResetService.sha256Hex(rawToken))
                .user(user)
                .expiryDate(Instant.now().plusSeconds(300))
                .used(false)
                .createdAt(Instant.now())
                .build();

        when(tokenRepository.findByTokenHash(PasswordResetService.sha256Hex(rawToken))).thenReturn(Optional.of(stored));
        when(passwordEncoder.matches("newSecret123", "encoded-old")).thenReturn(false);
        when(passwordEncoder.encode("newSecret123")).thenReturn("encoded-new");

        ResetPasswordRequestDTO req = new ResetPasswordRequestDTO();
        req.setToken(rawToken);
        req.setNewPassword("newSecret123");

        MessageResponseDTO res = service.resetPassword(req);

        assertEquals("encoded-new", user.getPassword());
        assertTrue(stored.isUsed());
        assertNotNull(res.getMessage());
        verify(userRepository).save(user);
        verify(tokenRepository).save(stored);
        verify(refreshTokenService).deleteByUser(user);
    }

    @Test
    void resetPassword_expiredToken_deletesAndThrowsInvalidToken() {
        String rawToken = "expired-token";
        PasswordResetToken stored = PasswordResetToken.builder()
                .id(5L)
                .tokenHash(PasswordResetService.sha256Hex(rawToken))
                .user(user)
                .expiryDate(Instant.now().minusSeconds(10))
                .used(false)
                .createdAt(Instant.now().minusSeconds(1000))
                .build();

        when(tokenRepository.findByTokenHash(PasswordResetService.sha256Hex(rawToken))).thenReturn(Optional.of(stored));

        ResetPasswordRequestDTO req = new ResetPasswordRequestDTO();
        req.setToken(rawToken);
        req.setNewPassword("newSecret123");

        assertThrows(InvalidTokenException.class, () -> service.resetPassword(req));
        verify(tokenRepository).delete(stored);
        verify(userRepository, never()).save(any());
    }

    @Test
    void resetPassword_usedToken_throwsInvalidToken() {
        String rawToken = "used-token";
        PasswordResetToken stored = PasswordResetToken.builder()
                .id(5L)
                .tokenHash(PasswordResetService.sha256Hex(rawToken))
                .user(user)
                .expiryDate(Instant.now().plusSeconds(300))
                .used(true)
                .createdAt(Instant.now())
                .build();

        when(tokenRepository.findByTokenHash(PasswordResetService.sha256Hex(rawToken))).thenReturn(Optional.of(stored));

        ResetPasswordRequestDTO req = new ResetPasswordRequestDTO();
        req.setToken(rawToken);
        req.setNewPassword("newSecret123");

        assertThrows(InvalidTokenException.class, () -> service.resetPassword(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void resetPassword_samePassword_throwsBadRequest() {
        String rawToken = "valid-token";
        PasswordResetToken stored = PasswordResetToken.builder()
                .id(5L)
                .tokenHash(PasswordResetService.sha256Hex(rawToken))
                .user(user)
                .expiryDate(Instant.now().plusSeconds(300))
                .used(false)
                .createdAt(Instant.now())
                .build();

        when(tokenRepository.findByTokenHash(PasswordResetService.sha256Hex(rawToken))).thenReturn(Optional.of(stored));
        when(passwordEncoder.matches("oldPass123", "encoded-old")).thenReturn(true);

        ResetPasswordRequestDTO req = new ResetPasswordRequestDTO();
        req.setToken(rawToken);
        req.setNewPassword("oldPass123");

        assertThrows(BadRequestException.class, () -> service.resetPassword(req));
        assertFalse(stored.isUsed());
    }
}
