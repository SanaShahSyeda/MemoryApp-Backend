package com.spring.memory.service;

import com.spring.memory.dto.DeleteResponseDTO;
import com.spring.memory.dto.MessageResponseDTO;
import com.spring.memory.dto.user.DeleteAccountDTO;
import com.spring.memory.dto.user.LoginResponseDTO;
import com.spring.memory.dto.user.UpdateEmailDTO;
import com.spring.memory.dto.user.UpdatePasswordDTO;
import com.spring.memory.dto.user.UpdateProfileDTO;
import com.spring.memory.dto.user.UserDTO;
import com.spring.memory.entity.Board;
import com.spring.memory.entity.Memory;
import com.spring.memory.entity.User;
import com.spring.memory.exception.BadRequestException;
import com.spring.memory.repository.BoardRepository;
import com.spring.memory.repository.MemoryRepository;
import com.spring.memory.repository.PasswordResetTokenRepository;
import com.spring.memory.repository.UserRepository;
import com.spring.memory.security.JWTTokenProvider;
import com.spring.memory.util.FetchCloudinaryPublicId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class UserService {
    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final BoardRepository boardRepository;
    private final MemoryRepository memoryRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final CloudinaryService cloudinaryService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final JWTTokenProvider jwtTokenProvider;

    public UserService(UserRepository userRepository,
                       BoardRepository boardRepository,
                       MemoryRepository memoryRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository,
                       CloudinaryService cloudinaryService,
                       PasswordEncoder passwordEncoder,
                       RefreshTokenService refreshTokenService,
                       JWTTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.boardRepository = boardRepository;
        this.memoryRepository = memoryRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.cloudinaryService = cloudinaryService;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional(readOnly = true)
    public UserDTO getCurrentUser(Integer id) {
        User user = findUserOrThrow(id);
        return mapToDTO(user);
    }

    @Transactional
    public ResponseEntity<UserDTO> updateProfile(Integer id, UpdateProfileDTO req) {
        User user = findUserOrThrow(id);

        // Remove avatar explicitly
        if (Boolean.TRUE.equals(req.getRemoveAvatar())) {
            deleteCloudinaryUrlIfPresent(user.getAvatarUrl());
            user.setAvatarUrl(null);
        }

        MultipartFile avatar = req.getAvatar();
        if (avatar != null && !avatar.isEmpty()) {
            deleteCloudinaryUrlIfPresent(user.getAvatarUrl());
            String uploadedUrl = cloudinaryService.upload(avatar).getUrl();
            user.setAvatarUrl(uploadedUrl);
        }

        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
        return ResponseEntity.ok(mapToDTO(user));
    }

    @Transactional
    public LoginResponseDTO updateEmail(Integer id, UpdateEmailDTO req) {
        User user = findUserOrThrow(id);
        verifyCurrentPassword(req.getCurrentPassword(), user);

        String normalizedNewEmail = req.getNewEmail().trim().toLowerCase(Locale.ROOT);
        if (normalizedNewEmail.equalsIgnoreCase(user.getEmail())) {
            throw new BadRequestException("New email must be different from current email");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedNewEmail)) {
            throw new BadRequestException("User with this email already exists");
        }

        user.setEmail(normalizedNewEmail);
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);

        // JWT subject is the user's email, so issue a fresh access + refresh token pair
        String newAccessToken = jwtTokenProvider.generateTokenFromUsername(saved.getEmail());
        String newRefreshToken = refreshTokenService.createRefreshToken(saved);

        return LoginResponseDTO.builder()
                .token(newAccessToken)
                .refreshToken(newRefreshToken)
                .user(mapToDTO(saved))
                .build();
    }

    @Transactional
    public MessageResponseDTO updatePassword(Integer id, UpdatePasswordDTO req) {
        User user = findUserOrThrow(id);
        verifyCurrentPassword(req.getCurrentPassword(), user);

        if (passwordEncoder.matches(req.getNewPassword(), user.getPassword())) {
            throw new BadRequestException("New password must be different from current password");
        }

        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        refreshTokenService.deleteByUser(user);
        return new MessageResponseDTO("Password updated successfully. Please log in again.");
    }

    @Transactional
    public DeleteResponseDTO<UserDTO> deleteAccount(Integer id, DeleteAccountDTO req) {
        User user = findUserOrThrow(id);
        verifyCurrentPassword(req.getCurrentPassword(), user);

        UserDTO deletedUserDto = mapToDTO(user);
        List<String> publicIdsToDelete = collectUserMediaPublicIds(user);

        refreshTokenService.deleteByUser(user);
        passwordResetTokenRepository.deleteByUser(user);
        userRepository.delete(user);
        userRepository.flush();

        for (String publicId : publicIdsToDelete) {
            try {
                cloudinaryService.delete(publicId);
            } catch (Exception ex) {
                log.warn("Failed to delete Cloudinary asset {} during account deletion for user {}: {}",
                        publicId, id, ex.getMessage());
            }
        }

        return new DeleteResponseDTO<>("Account deleted successfully", deletedUserDto);
    }

    private User findUserOrThrow(Integer id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new BadRequestException("User not found"));
    }

    private void verifyCurrentPassword(String rawPassword, User user) {
        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new BadRequestException("Current password is incorrect");
        }
    }

    private List<String> collectUserMediaPublicIds(User user) {
        List<String> publicIds = new ArrayList<>();
        addPublicIdIfPresent(publicIds, user.getAvatarUrl());

        for (Board board : boardRepository.findAllByUserId(user.getId())) {
            addPublicIdIfPresent(publicIds, board.getCoverPhoto());
        }

        for (Memory memory : memoryRepository.findByBoard_UserId(user.getId())) {
            String mediaUrl = memory.getMediaUrl();
            if (mediaUrl == null || mediaUrl.isBlank()) {
                continue;
            }
            for (String url : mediaUrl.split(",")) {
                addPublicIdIfPresent(publicIds, url.trim());
            }
        }

        return publicIds;
    }

    private void addPublicIdIfPresent(List<String> publicIds, String url) {
        String publicId = FetchCloudinaryPublicId.extractPublicId(url);
        if (publicId != null && !publicId.isBlank()) {
            publicIds.add(publicId);
        }
    }

    private void deleteCloudinaryUrlIfPresent(String url) {
        String publicId = FetchCloudinaryPublicId.extractPublicId(url);
        if (publicId != null && !publicId.isBlank()) {
            cloudinaryService.delete(publicId);
        }
    }

    private UserDTO mapToDTO(User user) {
        return new UserDTO(
                user.getEmail(),
                user.getAvatarUrl(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
