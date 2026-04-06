package com.example.eventmanager.repo;

import com.example.eventmanager.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, Long> {
    Optional<UserEntity> findByUsernameIgnoreCase(String username);

    List<UserEntity> findTop10ByOrderByCompletedTasksCountDesc();

    List<UserEntity> findTop10ByOrderByPointsDesc();
}

