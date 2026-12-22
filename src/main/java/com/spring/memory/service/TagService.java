package com.spring.memory.service;

import com.spring.memory.dto.DeleteResponseDTO;
import com.spring.memory.dto.tag.CreateTagDTO;
import com.spring.memory.dto.tag.TagDTO;
import com.spring.memory.dto.tag.UpdateTagDTO;
import com.spring.memory.entity.Memory;
import com.spring.memory.entity.Tag;
import com.spring.memory.entity.User;
import com.spring.memory.exception.BadRequestException;
import com.spring.memory.mapper.TagMapper;
import com.spring.memory.repository.MemoryRepository;
import com.spring.memory.repository.TagRepository;
import com.spring.memory.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TagService {
    private final TagRepository tagRepo;
    private final TagMapper tagMapper;
    private final MemoryRepository memoryRepository;
    private final UserRepository userRepository;

    public TagService(TagRepository tagRepo,
                      TagMapper tagMapper,
                      MemoryRepository memoryRepository,
                      UserRepository userRepository) {
        this.tagRepo = tagRepo;
        this.tagMapper = tagMapper;
        this.memoryRepository = memoryRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public TagDTO createTag(CreateTagDTO req, Integer currentUserId) {
        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new BadRequestException("User not found"));

        String title = req.getTitle().trim();
        if (tagRepo.findByTitleAndUserId(title, currentUserId).isPresent()) {
            throw new BadRequestException("Tag with this title already exists");
        }

        Tag tag = Tag.builder()
                .title(title)
                .user(user)
                .build();
        Tag saved = tagRepo.save(tag);
        return tagMapper.toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<TagDTO> getAllTags(Integer currentUserId) {
        return tagRepo.findAllByUserId(currentUserId)
                .stream()
                .map(tagMapper::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public TagDTO getTagById(String id, Integer currentUserId) {
        Integer tid = Integer.valueOf(id);
        Tag tag = tagRepo.findByIdAndUserId(tid, currentUserId)
                .orElseThrow(() -> new BadRequestException("Tag not found or not owned by user"));
        return tagMapper.toDto(tag);
    }

    @Transactional
    public TagDTO updateTag(String id, @Valid UpdateTagDTO req, Integer currentUserId) {
        Integer tid = Integer.valueOf(id);
        Tag tag = tagRepo.findByIdAndUserId(tid, currentUserId)
                .orElseThrow(() -> new BadRequestException("Tag not found or not owned by user"));

        String newTitle = req.getTitle().trim();
        tagRepo.findByTitleAndUserId(newTitle, currentUserId)
                .filter(existing -> !existing.getId().equals(tid))
                .ifPresent(existing -> {
                    throw new BadRequestException("Tag with this title already exists");
                });

        tag.setTitle(newTitle);
        Tag saved = tagRepo.save(tag);
        return tagMapper.toDto(saved);
    }

    @Transactional
    public DeleteResponseDTO<TagDTO> deleteTagById(String id, Integer currentUserId) {
        Integer tid = Integer.valueOf(id);
        Tag tag = tagRepo.findByIdAndUserId(tid, currentUserId)
                .orElseThrow(() -> new BadRequestException("Tag not found or not owned by user"));

        // Find memories that contain this tag and remove the association
        List<Memory> memories = memoryRepository.findByTags_Id(tid);
        for (Memory m : memories) {
            m.getTags().removeIf(t -> t.getId().equals(tid));
            memoryRepository.save(m);
        }
        tagRepo.delete(tag);
        return new DeleteResponseDTO<>("Tag deleted successfully", tagMapper.toDto(tag));
    }
}
