package com.spring.memory.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spring.memory.configuration.SecurityConfig;
import com.spring.memory.dto.MessageResponseDTO;
import com.spring.memory.dto.user.ForgotPasswordRequestDTO;
import com.spring.memory.dto.user.ResetPasswordRequestDTO;
import com.spring.memory.exception.GlobalExceptionHandler;
import com.spring.memory.exception.InvalidTokenException;
import com.spring.memory.security.CustomUserDetailsService;
import com.spring.memory.security.JWTTokenProvider;
import com.spring.memory.service.AuthService;
import com.spring.memory.service.PasswordResetService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AuthControllerPasswordResetTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private PasswordResetService passwordResetService;

    @MockitoBean
    private JWTTokenProvider jwtTokenProvider;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @Test
    void forgotPassword_publicEndpoint_returns200AndGenericMessage() throws Exception {
        ForgotPasswordRequestDTO req = new ForgotPasswordRequestDTO();
        req.setEmail("user@example.com");

        when(passwordResetService.requestPasswordReset("user@example.com"))
                .thenReturn(new MessageResponseDTO(
                        "If an account with that email exists, password reset instructions have been sent"));

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "If an account with that email exists, password reset instructions have been sent"));
    }

    @Test
    void forgotPassword_invalidEmail_returns400() throws Exception {
        ForgotPasswordRequestDTO req = new ForgotPasswordRequestDTO();
        req.setEmail("bad-email");

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errors[0].field").value("email"));

        verifyNoInteractions(passwordResetService);
    }

    @Test
    void resetPassword_publicEndpoint_returns200() throws Exception {
        ResetPasswordRequestDTO req = new ResetPasswordRequestDTO();
        req.setToken("raw-token-value");
        req.setNewPassword("newStrongPass123");

        when(passwordResetService.resetPassword(any(ResetPasswordRequestDTO.class)))
                .thenReturn(new MessageResponseDTO("Password has been reset successfully. Please log in again."));

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password has been reset successfully. Please log in again."));
    }

    @Test
    void resetPassword_shortPassword_returns400() throws Exception {
        ResetPasswordRequestDTO req = new ResetPasswordRequestDTO();
        req.setToken("raw-token-value");
        req.setNewPassword("12345");

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"));

        verifyNoInteractions(passwordResetService);
    }

    @Test
    void resetPassword_invalidToken_returns401() throws Exception {
        ResetPasswordRequestDTO req = new ResetPasswordRequestDTO();
        req.setToken("expired-or-bad");
        req.setNewPassword("newStrongPass123");

        when(passwordResetService.resetPassword(any(ResetPasswordRequestDTO.class)))
                .thenThrow(new InvalidTokenException("Invalid password reset token"));

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").value("Invalid password reset token"));
    }
}
