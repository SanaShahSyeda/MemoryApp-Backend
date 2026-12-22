package com.spring.memory.dto.board;

import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

@Data
public class UpdateBoardRequestDTO {
    @Size(max = 150, message = "Title must not exceed 150 characters")
    private String title;
    @Size(min = 10, max = 1000, message = "Description must be between 10 and 1000 characters")
    private String description;
    private MultipartFile coverPhoto;
    private String coverPhotoUrl;
    private Boolean removePhoto;
}
