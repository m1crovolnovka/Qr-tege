package com.example.eventmanager.repo;

import com.example.eventmanager.entity.UserEntity;
import com.example.eventmanager.entity.UserQuestPartnerEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserQuestPartnerRepository extends JpaRepository<UserQuestPartnerEntity, Long> {
    Optional<UserQuestPartnerEntity> findByUserAndPartner(UserEntity user, UserEntity partner);
    List<UserQuestPartnerEntity> findByUserOrderByCompletedTogetherCountDesc(UserEntity user);
}

