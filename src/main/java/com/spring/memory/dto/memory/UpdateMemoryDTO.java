package com.spring.memory.dto.memory;

import com.spring.memory.enumeration.MemoryStatus;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.util.Set;
import com.spring.memory.dto.tag.TagDTO;

@Data
public class UpdateMemoryDTO {
    @Size(max = 150, message = "Title must not exceed 150 characters")
    private String title;
    @Size(min = 10, message = "Content must be at least 10 characters")
    private String content;
    private String[] mediaUrl;
    private MemoryStatus status;
    private Integer boardId;
    private Set<String> tagTitles;
    private MultipartFile[] mediaFiles; // NEW uploads
    private Boolean clearMedia; // Explicit delete flag
    private Set<TagDTO> tags; // accept tags array (backward-compatible with tagIds)
}
