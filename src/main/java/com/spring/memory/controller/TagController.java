package com.spring.memory.controller;

import com.spring.memory.dto.DeleteResponseDTO;
import com.spring.memory.dto.tag.CreateTagDTO;
import com.spring.memory.dto.tag.TagDTO;
import com.spring.memory.dto.tag.UpdateTagDTO;
import com.spring.memory.entity.CustomUserDetails;
import com.spring.memory.service.TagService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tags")
public class TagController {
    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    @PostMapping("/create")
    public ResponseEntity<TagDTO> createTag(
            @Valid @RequestBody CreateTagDTO req,
            @AuthenticationPrincipal CustomUserDetails user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tagService.createTag(req, user.getId()));
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<TagDTO> updateTag(
            @PathVariable String id,
            @Valid @RequestBody UpdateTagDTO req,
            @AuthenticationPrincipal CustomUserDetails user) {
        return ResponseEntity.ok(tagService.updateTag(id, req, user.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TagDTO> getTagById(
            @PathVariable String id,
            @AuthenticationPrincipal CustomUserDetails user) {
        return ResponseEntity.ok(tagService.getTagById(id, user.getId()));
    }

    @GetMapping("/all")
    public ResponseEntity<List<TagDTO>> getAllTags(
            @AuthenticationPrincipal CustomUserDetails user) {
        return ResponseEntity.ok(tagService.getAllTags(user.getId()));
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<DeleteResponseDTO<TagDTO>> deleteTag(
            @PathVariable String id,
            @AuthenticationPrincipal CustomUserDetails user) {
        DeleteResponseDTO<TagDTO> response = tagService.deleteTagById(id, user.getId());
        return ResponseEntity.ok(response);
    }
}
