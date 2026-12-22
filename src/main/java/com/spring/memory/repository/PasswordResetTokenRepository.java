package com.spring.memory.repository;

import com.spring.memory.entity.PasswordResetToken;
import com.spring.memory.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    int deleteByUser(User user);
}
