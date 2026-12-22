package com.spring.memory.service;

import com.spring.memory.dto.DeleteResponseDTO;
import com.spring.memory.dto.MessageResponseDTO;
import com.spring.memory.dto.user.DeleteAccountDTO;
import com.spring.memory.dto.user.LoginResponseDTO;
import com.spring.memory.dto.user.UpdateEmailDTO;
import com.spring.memory.dto.user.UpdatePasswordDTO;
import com.spring.memory.dto.user.UpdateProfileDTO;
import com.spring.memory.dto.user.UserDTO;
import com.spring.memory.entity.Board;
import com.spring.memory.entity.Memory;
import com.spring.memory.entity.User;
import com.spring.memory.exception.BadRequestException;
import com.spring.memory.repository.BoardRepository;
import com.spring.memory.repository.MemoryRepository;
import com.spring.memory.repository.PasswordResetTokenRepository;
import com.spring.memory.repository.UserRepository;
import com.spring.memory.security.JWTTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private BoardRepository boardRepository;
    @Mock
    private MemoryRepository memoryRepository;
    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock
    private CloudinaryService cloudinaryService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private JWTTokenProvider jwtTokenProvider;

    @InjectMocks
    private UserService userService;

    private User existingUser;

    @BeforeEach
    void setUp() {
        existingUser = User.builder()
                .id(1)
                .email("old@example.com")
                .password("encoded-old")
                .avatarUrl("https://res.cloudinary.com/demo/image/upload/v1/memory/avatar123.png")
                .createdAt(Instant.now())
                .build();
    }

    @Test
    void getCurrentUser_returnsUserDto() {
        when(userRepository.findById(1)).thenReturn(Optional.of(existingUser));

        UserDTO dto = userService.getCurrentUser(1);

        assertEquals("old@example.com", dto.getEmail());
        assertEquals(existingUser.getAvatarUrl(), dto.getAvatarUrl());
        assertNotNull(dto.getCreatedAt());
    }

    @Test
    void updateProfile_removeAvatar_extractsPublicId() {
        when(userRepository.findById(1)).thenReturn(Optional.of(existingUser));
        UpdateProfileDTO req = new UpdateProfileDTO();
        req.setRemoveAvatar(true);

        var response = userService.updateProfile(1, req);

        verify(cloudinaryService).delete("memory/avatar123");
        assertNull(response.getBody().getAvatarUrl());
        assertNotNull(existingUser.getUpdatedAt());
    }

    @Test
    void updateEmail_validRequest_normalizesEmailAndRotatesTokens() {
        when(userRepository.findById(1)).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("secret123", "encoded-old")).thenReturn(true);
        when(userRepository.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtTokenProvider.generateTokenFromUsername("new@example.com")).thenReturn("new-jwt");
        when(refreshTokenService.createRefreshToken(existingUser)).thenReturn("new-refresh");

        UpdateEmailDTO req = new UpdateEmailDTO();
        req.setNewEmail("  New@Example.com ");
        req.setCurrentPassword("secret123");

        LoginResponseDTO res = userService.updateEmail(1, req);

        assertEquals("new@example.com", existingUser.getEmail());
        assertEquals("new-jwt", res.getToken());
        assertEquals("new-refresh", res.getRefreshToken());
        assertEquals("new@example.com", res.getUser().getEmail());
    }

    @Test
    void updateEmail_wrongPassword_throwsBadRequest() {
        when(userRepository.findById(1)).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("wrong", "encoded-old")).thenReturn(false);

        UpdateEmailDTO req = new UpdateEmailDTO();
        req.setNewEmail("new@example.com");
        req.setCurrentPassword("wrong");

        assertThrows(BadRequestException.class, () -> userService.updateEmail(1, req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateEmail_duplicateEmail_throwsBadRequest() {
        when(userRepository.findById(1)).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("secret123", "encoded-old")).thenReturn(true);
        when(userRepository.existsByEmailIgnoreCase("taken@example.com")).thenReturn(true);

        UpdateEmailDTO req = new UpdateEmailDTO();
        req.setNewEmail("taken@example.com");
        req.setCurrentPassword("secret123");

        assertThrows(BadRequestException.class, () -> userService.updateEmail(1, req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void updatePassword_validRequest_encodesAndRevokesRefreshTokens() {
        when(userRepository.findById(1)).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("oldPass123", "encoded-old")).thenReturn(true);
        when(passwordEncoder.matches("newPass456", "encoded-old")).thenReturn(false);
        when(passwordEncoder.encode("newPass456")).thenReturn("encoded-new");

        UpdatePasswordDTO req = new UpdatePasswordDTO();
        req.setCurrentPassword("oldPass123");
        req.setNewPassword("newPass456");

        MessageResponseDTO res = userService.updatePassword(1, req);

        assertEquals("encoded-new", existingUser.getPassword());
        assertNotNull(res.getMessage());
        verify(userRepository).save(existingUser);
        verify(refreshTokenService).deleteByUser(existingUser);
    }

    @Test
    void updatePassword_sameAsCurrent_throwsBadRequest() {
        when(userRepository.findById(1)).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("oldPass123", "encoded-old")).thenReturn(true);

        UpdatePasswordDTO req = new UpdatePasswordDTO();
        req.setCurrentPassword("oldPass123");
        req.setNewPassword("oldPass123");

        assertThrows(BadRequestException.class, () -> userService.updatePassword(1, req));
        verify(refreshTokenService, never()).deleteByUser(any());
    }

    @Test
    void deleteAccount_deletesUserTokensAndCloudinaryMediaBestEffort() {
        Board board = Board.builder()
                .id(10)
                .coverPhoto("https://res.cloudinary.com/demo/image/upload/v1/memory/board10.jpg")
                .user(existingUser)
                .build();
        Memory memory = Memory.builder()
                .id(20)
                .mediaUrl("https://res.cloudinary.com/demo/image/upload/v1/memory/mem1.png, https://res.cloudinary.com/demo/image/upload/v1/memory/mem2.jpg")
                .board(board)
                .build();

        when(userRepository.findById(1)).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("secret123", "encoded-old")).thenReturn(true);
        when(boardRepository.findAllByUserId(1)).thenReturn(List.of(board));
        when(memoryRepository.findByBoard_UserId(1)).thenReturn(List.of(memory));
        lenient().when(cloudinaryService.delete("memory/board10")).thenThrow(new RuntimeException("Cloudinary down"));

        DeleteAccountDTO req = new DeleteAccountDTO();
        req.setCurrentPassword("secret123");

        DeleteResponseDTO<UserDTO> res = userService.deleteAccount(1, req);

        assertEquals("Account deleted successfully", res.getMessage());
        assertEquals("old@example.com", res.getData().getEmail());
        verify(refreshTokenService).deleteByUser(existingUser);
        verify(passwordResetTokenRepository).deleteByUser(existingUser);
        verify(userRepository).delete(existingUser);
        verify(userRepository).flush();
        verify(cloudinaryService).delete("memory/avatar123");
        verify(cloudinaryService).delete("memory/board10");
        verify(cloudinaryService).delete("memory/mem1");
        verify(cloudinaryService).delete("memory/mem2");
    }

    @Test
    void deleteAccount_wrongPassword_throwsAndDoesNotDelete() {
        when(userRepository.findById(1)).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("wrong", "encoded-old")).thenReturn(false);

        DeleteAccountDTO req = new DeleteAccountDTO();
        req.setCurrentPassword("wrong");

        assertThrows(BadRequestException.class, () -> userService.deleteAccount(1, req));
        verify(userRepository, never()).delete(any());
        verify(cloudinaryService, never()).delete(any());
    }
}
