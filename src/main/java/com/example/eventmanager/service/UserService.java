package com.example.eventmanager.service;

import com.example.eventmanager.entity.Difficulty;
import com.example.eventmanager.entity.UserEntity;
import com.example.eventmanager.repo.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class UserService {
    private final UserRepository users;
    private final AdminService adminService;

    public UserService(UserRepository users, AdminService adminService) {
        this.users = users;
        this.adminService = adminService;
    }

    @Transactional
    public UserEntity getOrCreateByTelegram(String username, long chatId, String firstName, String lastName) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Telegram username is required");
        }
        String normalized = username.replace("@", "").trim();
        UserEntity user = users.findByUsernameIgnoreCase(normalized).orElseGet(() -> new UserEntity(normalized, chatId, firstName, lastName));
        user.setUsername(normalized);
        user.setTelegramChatId(chatId);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        return users.save(user);
    }

    @Transactional(readOnly = true)
    public Optional<UserEntity> findByUsername(String username) {
        if (username == null) return Optional.empty();
        String normalized = username.replace("@", "").trim();
        if (normalized.isBlank()) return Optional.empty();
        return users.findByUsernameIgnoreCase(normalized);
    }

    @Transactional(readOnly = true)
    public Optional<UserEntity> findById(Long id) {
        return users.findById(id);
    }

    @Transactional(readOnly = true)
    public List<UserEntity> top10() {
        return users.findTop10ByOrderByCompletedTasksCountDesc();
    }

    @Transactional(readOnly = true)
    public List<UserEntity> all() {
        return users.findAll();
    }

    @Transactional(readOnly = true)
    public List<Long> adminChatIds() {
        List<Long> out = new java.util.ArrayList<>();
        for (UserEntity u : users.findAll()) {
            if (adminService.isAdmin(null, u.getUsername())) {
                out.add(u.getTelegramChatId());
            }
        }
        return out;
    }

    @Transactional
    public void addPoints(Long userId, Difficulty difficulty) {
        UserEntity user = users.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        int pointsToAdd = switch (difficulty) {
            case EASY -> 1;
            case MEDIUM -> 3;
            case HARD -> 7;
        };

        user.setPoints(user.getPoints() + pointsToAdd);
        users.save(user);
    }

    @Transactional(readOnly = true)
    public List<UserEntity> getTopByPoints() {
        return users.findTop10ByOrderByPointsDesc();
    }
}

