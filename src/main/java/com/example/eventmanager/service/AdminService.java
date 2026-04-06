package com.example.eventmanager.service;

import com.example.eventmanager.config.AppProperties;
import com.example.eventmanager.entity.Difficulty;
import com.example.eventmanager.entity.QuestTaskEntity;
import com.example.eventmanager.repo.QuestTaskRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AdminService {
    private final Set<String> adminUsernamesLower;
    private final Set<Long> adminIds;
    private final QuestTaskRepository questTaskRepository;

    public AdminService(AppProperties props, QuestTaskRepository questTaskRepository ) {
        this.adminUsernamesLower = new HashSet<>(props.getAdmin().parseUsernames());
        this.adminIds = new HashSet<>(props.getAdmin().parseIds());
        this.questTaskRepository = questTaskRepository;
    }

    public boolean isAdmin(Long telegramUserId, String username) {
        if (telegramUserId != null && adminIds.contains(telegramUserId)) return true;
        if (username == null) return false;
        return adminUsernamesLower.contains(username.toLowerCase());
    }
    @Transactional
    public void addNewTask(String description, Difficulty difficulty) {
        QuestTaskEntity task = new QuestTaskEntity(description,difficulty);
        questTaskRepository.save(task);
    }
    public List<QuestTaskEntity> getAllTasks() {
        return questTaskRepository.findAllByOrderByIdDesc();
    }

    @Transactional
    public void deleteTask(Long id) {
        questTaskRepository.deleteById(id);
    }

    public Page<QuestTaskEntity> getTasksPage(int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("id").descending());
        return questTaskRepository.findAll(pageable);
    }
}

