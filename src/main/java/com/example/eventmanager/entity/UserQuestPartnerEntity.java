package com.example.eventmanager.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "user_quest_partners",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_partner_pair", columnNames = {"user_id", "partner_id"})
        },
        indexes = {
                @Index(name = "ix_partner_user", columnList = "user_id")
        }
)
public class UserQuestPartnerEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "partner_id", nullable = false)
    private UserEntity partner;

    @Column(nullable = false)
    private int completedTogetherCount = 0;

    protected UserQuestPartnerEntity() {}

    public UserQuestPartnerEntity(UserEntity user, UserEntity partner) {
        this.user = user;
        this.partner = partner;
    }

    public Long getId() {
        return id;
    }

    public UserEntity getUser() {
        return user;
    }

    public UserEntity getPartner() {
        return partner;
    }

    public int getCompletedTogetherCount() {
        return completedTogetherCount;
    }

    public void incrementCompletedTogetherCount() {
        this.completedTogetherCount++;
    }
}

