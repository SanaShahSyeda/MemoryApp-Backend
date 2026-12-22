package com.spring.memory.dto.user;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DeleteAccountDTO {
    @NotBlank(message = "Current password is required")
    private String currentPassword;
}
