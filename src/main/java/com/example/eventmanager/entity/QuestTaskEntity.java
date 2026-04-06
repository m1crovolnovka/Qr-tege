package com.example.eventmanager.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "quest_tasks",
        indexes = {
                @Index(name = "ix_tasks_difficulty", columnList = "difficulty")
        }
)
public class QuestTaskEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 2048)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Difficulty difficulty;

    protected QuestTaskEntity() {}

    public QuestTaskEntity(String description, Difficulty difficulty) {
        this.description = description;
        this.difficulty = difficulty;
    }

    public Long getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Difficulty difficulty) {
        this.difficulty = difficulty;
    }
}

