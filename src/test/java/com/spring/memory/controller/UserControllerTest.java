package com.spring.memory.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spring.memory.configuration.SecurityConfig;
import com.spring.memory.dto.DeleteResponseDTO;
import com.spring.memory.dto.MessageResponseDTO;
import com.spring.memory.dto.user.DeleteAccountDTO;
import com.spring.memory.dto.user.LoginResponseDTO;
import com.spring.memory.dto.user.UpdateEmailDTO;
import com.spring.memory.dto.user.UpdatePasswordDTO;
import com.spring.memory.dto.user.UserDTO;
import com.spring.memory.entity.CustomUserDetails;
import com.spring.memory.entity.User;
import com.spring.memory.exception.GlobalExceptionHandler;
import com.spring.memory.security.CustomUserDetailsService;
import com.spring.memory.security.JWTTokenProvider;
import com.spring.memory.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JWTTokenProvider jwtTokenProvider;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    private CustomUserDetails principal;
    private UserDTO userDto;

    @BeforeEach
    void setUp() {
        User u = User.builder()
                .id(42)
                .email("user@example.com")
                .password("encoded")
                .avatarUrl("https://res.cloudinary.com/demo/image/upload/v1/memory/a.png")
                .createdAt(Instant.parse("2026-01-01T00:00:00Z"))
                .updatedAt(Instant.parse("2026-01-02T00:00:00Z"))
                .build();
        principal = new CustomUserDetails(u);
        userDto = new UserDTO(u.getEmail(), u.getAvatarUrl(), u.getCreatedAt(), u.getUpdatedAt());
    }

    @Test
    void getCurrentUser_unauthenticated_isRejected() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    void getCurrentUser_authenticated_returns200() throws Exception {
        when(userService.getCurrentUser(42)).thenReturn(userDto);

        mockMvc.perform(get("/api/v1/users/me").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@example.com"))
                .andExpect(jsonPath("$.avatarUrl").value(userDto.getAvatarUrl()));
    }

    @Test
    void updateEmail_validRequest_returns200AndFreshTokens() throws Exception {
        UpdateEmailDTO req = new UpdateEmailDTO();
        req.setNewEmail("new@example.com");
        req.setCurrentPassword("secret123");

        UserDTO updatedDto = new UserDTO("new@example.com", userDto.getAvatarUrl(), userDto.getCreatedAt(), Instant.now());
        LoginResponseDTO res = LoginResponseDTO.builder()
                .token("new-access-jwt")
                .refreshToken("new-refresh-token")
                .user(updatedDto)
                .build();
        when(userService.updateEmail(eq(42), any(UpdateEmailDTO.class))).thenReturn(res);

        mockMvc.perform(patch("/api/v1/users/me/email")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("new-access-jwt"))
                .andExpect(jsonPath("$.refreshToken").value("new-refresh-token"))
                .andExpect(jsonPath("$.user.email").value("new@example.com"));
    }

    @Test
    void updateEmail_invalidEmail_returns400() throws Exception {
        UpdateEmailDTO req = new UpdateEmailDTO();
        req.setNewEmail("not-an-email");
        req.setCurrentPassword("secret123");

        mockMvc.perform(patch("/api/v1/users/me/email")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errors[0].field").value("newEmail"));

        verifyNoInteractions(userService);
    }

    @Test
    void updatePassword_validRequest_returns200() throws Exception {
        UpdatePasswordDTO req = new UpdatePasswordDTO();
        req.setCurrentPassword("oldPass123");
        req.setNewPassword("newPass456");

        when(userService.updatePassword(eq(42), any(UpdatePasswordDTO.class)))
                .thenReturn(new MessageResponseDTO("Password updated successfully. Please log in again."));

        mockMvc.perform(patch("/api/v1/users/me/password")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password updated successfully. Please log in again."));
    }

    @Test
    void updatePassword_tooShort_returns400() throws Exception {
        UpdatePasswordDTO req = new UpdatePasswordDTO();
        req.setCurrentPassword("oldPass123");
        req.setNewPassword("short");

        mockMvc.perform(patch("/api/v1/users/me/password")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"));

        verifyNoInteractions(userService);
    }

    @Test
    void deleteAccount_validRequest_returns200() throws Exception {
        DeleteAccountDTO req = new DeleteAccountDTO();
        req.setCurrentPassword("secret123");

        when(userService.deleteAccount(eq(42), any(DeleteAccountDTO.class)))
                .thenReturn(new DeleteResponseDTO<>("Account deleted successfully", userDto));

        mockMvc.perform(delete("/api/v1/users/me")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Account deleted successfully"))
                .andExpect(jsonPath("$.data.email").value("user@example.com"));
    }

    @Test
    void deleteAccount_blankPassword_returns400() throws Exception {
        DeleteAccountDTO req = new DeleteAccountDTO();
        req.setCurrentPassword("");

        mockMvc.perform(delete("/api/v1/users/me")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errors[0].field").value("currentPassword"));

        verifyNoInteractions(userService);
    }
}
