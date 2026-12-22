package com.spring.memory.repository;

import com.spring.memory.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TagRepository extends JpaRepository<Tag, Integer> {
    Optional<Tag> findByTitleAndUserId(String title, Integer userId);
    Optional<Tag> findByIdAndUserId(Integer id, Integer userId);
    List<Tag> findAllByUserId(Integer userId);
}