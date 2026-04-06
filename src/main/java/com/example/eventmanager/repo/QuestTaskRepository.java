package com.example.eventmanager.repo;

import com.example.eventmanager.entity.Difficulty;
import com.example.eventmanager.entity.QuestTaskEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestTaskRepository extends JpaRepository<QuestTaskEntity, Long> {
    List<QuestTaskEntity> findByDifficulty(Difficulty difficulty);
    List<QuestTaskEntity> findAllByOrderByIdDesc();
    Page<QuestTaskEntity> findAll(Pageable pageable);
}

