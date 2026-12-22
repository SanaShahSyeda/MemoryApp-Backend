package com.spring.memory.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateEmailDTO {
    @NotBlank(message = "New email is required")
    @Email(message = "Email should be valid")
    @Size(max = 150, message = "Email must not exceed 150 characters")
    private String newEmail;

    @NotBlank(message = "Current password is required")
    private String currentPassword;
}
