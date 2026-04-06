package com.example.eventmanager.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "quest_assignments",
        indexes = {
                @Index(name = "ix_assignments_status", columnList = "status"),
                @Index(name = "ix_assignments_user_a", columnList = "userA_id,status"),
                @Index(name = "ix_assignments_user_b", columnList = "userB_id,status")
        }
)
public class QuestAssignmentEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    private UserEntity userA;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    private UserEntity userB;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    private QuestTaskEntity task;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TaskStatus status = TaskStatus.ASSIGNED;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    private Instant completedAt;
    private Instant reviewedAt;

    @Column(length = 256)
    private String proofFileId;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private ProofType proofType;

    @ManyToOne(fetch = FetchType.LAZY)
    private UserEntity proofSubmittedBy;

    protected QuestAssignmentEntity() {}

    public QuestAssignmentEntity(UserEntity userA, UserEntity userB, QuestTaskEntity task) {
        this.userA = userA;
        this.userB = userB;
        this.task = task;
    }

    public Long getId() {
        return id;
    }

    public UserEntity getUserA() {
        return userA;
    }

    public UserEntity getUserB() {
        return userB;
    }

    public QuestTaskEntity getTask() {
        return task;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(Instant reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public String getProofFileId() {
        return proofFileId;
    }

    public void setProofFileId(String proofFileId) {
        this.proofFileId = proofFileId;
    }

    public ProofType getProofType() {
        return proofType;
    }

    public void setProofType(ProofType proofType) {
        this.proofType = proofType;
    }

    public UserEntity getProofSubmittedBy() {
        return proofSubmittedBy;
    }

    public void setProofSubmittedBy(UserEntity proofSubmittedBy) {
        this.proofSubmittedBy = proofSubmittedBy;
    }

    public boolean hasUser(UserEntity user) {
        if (user == null) return false;
        return user.getId().equals(userA.getId()) || user.getId().equals(userB.getId());
    }

    public UserEntity other(UserEntity user) {
        if (user.getId().equals(userA.getId())) return userB;
        return userA;
    }
}

