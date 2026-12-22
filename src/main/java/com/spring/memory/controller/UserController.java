package com.spring.memory.controller;

import com.spring.memory.dto.DeleteResponseDTO;
import com.spring.memory.dto.MessageResponseDTO;
import com.spring.memory.dto.user.DeleteAccountDTO;
import com.spring.memory.dto.user.LoginResponseDTO;
import com.spring.memory.dto.user.UpdateEmailDTO;
import com.spring.memory.dto.user.UpdatePasswordDTO;
import com.spring.memory.dto.user.UpdateProfileDTO;
import com.spring.memory.dto.user.UserDTO;
import com.spring.memory.entity.CustomUserDetails;
import com.spring.memory.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserDTO> getCurrentUser(@AuthenticationPrincipal CustomUserDetails user) {
        return ResponseEntity.ok(userService.getCurrentUser(user.getId()));
    }

    @PutMapping(value = "/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UserDTO> updateProfile(
            @Valid @ModelAttribute UpdateProfileDTO req,
            @AuthenticationPrincipal CustomUserDetails user
    ) {
        return userService.updateProfile(user.getId(), req);
    }

    @PatchMapping("/me/email")
    public ResponseEntity<LoginResponseDTO> updateEmail(
            @Valid @RequestBody UpdateEmailDTO req,
            @AuthenticationPrincipal CustomUserDetails user
    ) {
        return ResponseEntity.ok(userService.updateEmail(user.getId(), req));
    }

    @PatchMapping("/me/password")
    public ResponseEntity<MessageResponseDTO> updatePassword(
            @Valid @RequestBody UpdatePasswordDTO req,
            @AuthenticationPrincipal CustomUserDetails user
    ) {
        return ResponseEntity.ok(userService.updatePassword(user.getId(), req));
    }

    @DeleteMapping("/me")
    public ResponseEntity<DeleteResponseDTO<UserDTO>> deleteAccount(
            @Valid @RequestBody DeleteAccountDTO req,
            @AuthenticationPrincipal CustomUserDetails user
    ) {
        return ResponseEntity.ok(userService.deleteAccount(user.getId(), req));
    }
}
