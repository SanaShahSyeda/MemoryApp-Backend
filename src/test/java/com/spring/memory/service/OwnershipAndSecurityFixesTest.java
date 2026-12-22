package com.spring.memory.service;

import com.spring.memory.dto.board.BoardDTO;
import com.spring.memory.dto.board.CreateBoardDTO;
import com.spring.memory.dto.memory.CreateMemoryDTO;
import com.spring.memory.dto.memory.MemoryDTO;
import com.spring.memory.dto.memory.UpdateMemoryDTO;
import com.spring.memory.dto.tag.CreateTagDTO;
import com.spring.memory.dto.tag.TagDTO;
import com.spring.memory.dto.tag.UpdateTagDTO;
import com.spring.memory.dto.user.LogoutResponseDTO;
import com.spring.memory.dto.user.UserDTO;
import com.spring.memory.entity.Board;
import com.spring.memory.entity.Memory;
import com.spring.memory.entity.Tag;
import com.spring.memory.entity.User;
import com.spring.memory.exception.BadRequestException;
import com.spring.memory.mapper.BoardMapper;
import com.spring.memory.mapper.MemoryMapper;
import com.spring.memory.mapper.TagMapper;
import com.spring.memory.repository.BoardRepository;
import com.spring.memory.repository.MemoryRepository;
import com.spring.memory.repository.TagRepository;
import com.spring.memory.repository.UserRepository;
import com.spring.memory.security.JWTTokenProvider;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OwnershipAndSecurityFixesTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private BoardRepository boardRepository;
    @Mock
    private MemoryRepository memoryRepository;
    @Mock
    private TagRepository tagRepository;
    @Mock
    private CloudinaryService cloudinaryService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JWTTokenProvider jwtTokenProvider;
    @Mock
    private RefreshTokenService refreshTokenService;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void logout_returnsUserDtoWithoutRawEntity() {
        User user = User.builder()
                .id(1)
                .email("u@example.com")
                .password("$2a$10$secretHash")
                .avatarUrl("https://example.com/a.png")
                .createdAt(Instant.now())
                .build();
        when(userRepository.findById(1)).thenReturn(Optional.of(user));

        AuthService authService = new AuthService(
                userRepository, passwordEncoder, authenticationManager, jwtTokenProvider, refreshTokenService);

        LogoutResponseDTO res = authService.logout(1);

        assertEquals("Logged out successfully", res.getMessage());
        assertInstanceOf(UserDTO.class, res.getUser());
        assertEquals("u@example.com", res.getUser().getEmail());
        verify(refreshTokenService).deleteByUser(user);
    }

    @Test
    void getBoardById_rejectsNonOwner() {
        when(boardRepository.findByIdAndUserId(10, 2)).thenReturn(Optional.empty());
        BoardService boardService = new BoardService(boardRepository, userRepository, new BoardMapper(), cloudinaryService);

        assertThrows(BadRequestException.class, () -> boardService.getBoardById(10, 2));
    }

    @Test
    void getBoardById_allowsOwner() {
        User owner = User.builder().id(1).email("owner@example.com").build();
        Board board = Board.builder().id(10).title("Trips").description("All my travel memories").user(owner).build();
        when(boardRepository.findByIdAndUserId(10, 1)).thenReturn(Optional.of(board));
        BoardService boardService = new BoardService(boardRepository, userRepository, new BoardMapper(), cloudinaryService);

        BoardDTO dto = boardService.getBoardById(10, 1);

        assertEquals(10, dto.getId());
        assertEquals("Trips", dto.getTitle());
    }

    @Test
    void getMemoryById_rejectsNonOwner() {
        User owner = User.builder().id(1).email("owner@example.com").build();
        Board board = Board.builder().id(10).user(owner).build();
        Memory memory = Memory.builder().id(99).board(board).build();
        when(memoryRepository.findById(99)).thenReturn(Optional.of(memory));

        MemoryService memoryService = new MemoryService(
                memoryRepository, boardRepository, new MemoryMapper(new TagMapper(), new BoardMapper()), tagRepository, cloudinaryService);

        assertThrows(BadRequestException.class, () -> memoryService.getMemoryById(99, 2));
    }

    @Test
    void getAllMemoriesOfBoard_rejectsNonOwner() {
        when(boardRepository.findByIdAndUserId(10, 2)).thenReturn(Optional.empty());
        MemoryService memoryService = new MemoryService(
                memoryRepository, boardRepository, new MemoryMapper(new TagMapper(), new BoardMapper()), tagRepository, cloudinaryService);

        assertThrows(BadRequestException.class, () -> memoryService.getAllMemoriesOfBoard(10, 2, 0, 10));
        verifyNoInteractions(memoryRepository);
    }

    @Test
    void getAllMemoriesOfBoard_allowsOwner() {
        User owner = User.builder().id(1).email("owner@example.com").build();
        Board board = Board.builder().id(10).title("Trips").description("All my travel memories").user(owner).build();
        Memory memory = Memory.builder().id(99).title("Day 1").content("Long enough content text").board(board).build();
        when(boardRepository.findByIdAndUserId(10, 1)).thenReturn(Optional.of(board));
        when(memoryRepository.findByBoardId(10, PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(memory)));

        MemoryService memoryService = new MemoryService(
                memoryRepository, boardRepository, new MemoryMapper(new TagMapper(), new BoardMapper()), tagRepository, cloudinaryService);

        Page<MemoryDTO> page = memoryService.getAllMemoriesOfBoard(10, 1, 0, 10);

        assertEquals(1, page.getTotalElements());
    }

    @Test
    void createMemory_createsTagScopedToOwner() {
        User owner = User.builder().id(1).email("owner@example.com").build();
        Board board = Board.builder().id(10).title("Trips").description("All my travel memories").user(owner).build();
        when(boardRepository.findByIdAndUserId(10, 1)).thenReturn(Optional.of(board));
        when(tagRepository.findByTitleAndUserId("summer", 1)).thenReturn(Optional.empty());
        when(tagRepository.save(any(Tag.class))).thenAnswer(inv -> {
            Tag t = inv.getArgument(0);
            t.setId(5);
            return t;
        });
        when(memoryRepository.save(any(Memory.class))).thenAnswer(inv -> {
            Memory m = inv.getArgument(0);
            m.setId(100);
            return m;
        });

        CreateMemoryDTO req = new CreateMemoryDTO();
        req.setTitle("Beach");
        req.setContent("Sunny day at the beach");
        req.setTagTitles(Set.of("summer"));

        MemoryService memoryService = new MemoryService(
                memoryRepository, boardRepository, new MemoryMapper(new TagMapper(), new BoardMapper()), tagRepository, cloudinaryService);

        memoryService.createMemory(req, 1, 10);

        ArgumentCaptor<Tag> tagCaptor = ArgumentCaptor.forClass(Tag.class);
        verify(tagRepository).save(tagCaptor.capture());
        assertEquals(owner, tagCaptor.getValue().getUser());
        assertEquals("summer", tagCaptor.getValue().getTitle());
    }

    @Test
    void tagService_scopesCrudAndRejectsDuplicatesPerUser() {
        User owner = User.builder().id(1).email("owner@example.com").build();
        Tag tag = Tag.builder().id(5).title("travel").user(owner).build();
        TagService tagService = new TagService(tagRepository, new TagMapper(), memoryRepository, userRepository);

        when(userRepository.findById(1)).thenReturn(Optional.of(owner));
        when(tagRepository.findByTitleAndUserId("travel", 1)).thenReturn(Optional.of(tag));

        CreateTagDTO createDup = new CreateTagDTO();
        createDup.setTitle("travel");
        assertThrows(BadRequestException.class, () -> tagService.createTag(createDup, 1));

        when(tagRepository.findByIdAndUserId(5, 2)).thenReturn(Optional.empty());
        assertThrows(BadRequestException.class, () -> tagService.getTagById("5", 2));
        assertThrows(BadRequestException.class, () -> tagService.deleteTagById("5", 2));

        UpdateTagDTO updateReq = new UpdateTagDTO();
        updateReq.setTitle("renamed");
        assertThrows(BadRequestException.class, () -> tagService.updateTag("5", updateReq, 2));

        when(tagRepository.findAllByUserId(1)).thenReturn(List.of(tag));
        List<TagDTO> tags = tagService.getAllTags(1);
        assertEquals(1, tags.size());
        assertEquals("travel", tags.get(0).getTitle());
    }

    @Test
    void dtoValidation_matchesDatabaseAndEntityConstraints() {
        String title151 = "a".repeat(151);

        CreateBoardDTO board = new CreateBoardDTO();
        board.setTitle(title151);
        board.setDescription("short");
        assertEquals(2, validator.validate(board).size());

        CreateMemoryDTO memory = new CreateMemoryDTO();
        memory.setTitle(title151);
        memory.setContent("short");
        assertEquals(2, validator.validate(memory).size());

        UpdateMemoryDTO updateMemory = new UpdateMemoryDTO();
        updateMemory.setTitle(title151);
        updateMemory.setContent("short");
        assertEquals(2, validator.validate(updateMemory).size());
    }
}
