package com.example.eventmanager.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "users",
        indexes = {
                @Index(name = "ix_users_username", columnList = "username", unique = true),
                @Index(name = "ix_users_chat_id", columnList = "telegramChatId")
        }
)
public class UserEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String username;

    @Column(nullable = false)
    private Integer points = 0;

    @Column(nullable = false)
    private Long telegramChatId;

    @Column(length = 128)
    private String firstName;

    @Column(length = 128)
    private String lastName;

    @Column(nullable = false)
    private int completedTasksCount = 0;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected UserEntity() {}

    public UserEntity(String username, long telegramChatId, String firstName, String lastName) {
        this.username = username;
        this.telegramChatId = telegramChatId;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public Long getTelegramChatId() {
        return telegramChatId;
    }

    public void setTelegramChatId(Long telegramChatId) {
        this.telegramChatId = telegramChatId;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public int getCompletedTasksCount() {
        return completedTasksCount;
    }

    public void incrementCompletedTasksCount() {
        this.completedTasksCount++;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Integer getPoints() {
        return points;
    }

    public void setPoints(Integer points) {
        this.points = points;
    }
}

