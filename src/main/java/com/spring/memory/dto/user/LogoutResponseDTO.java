package com.spring.memory.dto.user;

import lombok.Data;

@Data
public class LogoutResponseDTO {
    private String message;
    private UserDTO user;
}
