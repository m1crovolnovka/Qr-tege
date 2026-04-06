package com.example.eventmanager.service;

import com.example.eventmanager.entity.*;
import com.example.eventmanager.repo.QuestAssignmentRepository;
import com.example.eventmanager.repo.QuestTaskRepository;
import com.example.eventmanager.repo.UserQuestPartnerRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class QuestService {
    private final QuestTaskRepository tasks;
    private final QuestAssignmentRepository assignments;
    private final UserQuestPartnerRepository partners;
    private final UserService userService;

    public QuestService(QuestTaskRepository tasks, QuestAssignmentRepository assignments, UserQuestPartnerRepository partners, UserService userService) {
        this.tasks = tasks;
        this.assignments = assignments;
        this.partners = partners;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public Optional<QuestAssignmentEntity> findActiveForUser(UserEntity user) {
        return assignments.findActiveForUser(user);
    }

    @Transactional
    public Optional<QuestAssignmentEntity> cancelActiveForUser(UserEntity user) {
        Optional<QuestAssignmentEntity> active = assignments.findActiveForUser(user);
        if (active.isEmpty()) return Optional.empty();
        QuestAssignmentEntity a = active.get();
        assignments.delete(a);
        return Optional.of(a);
    }

    @Transactional
    public CreateQuestResult createQuest(UserEntity initiator, UserEntity partner, Difficulty difficulty) {
        if (initiator.getId().equals(partner.getId())) {
            return CreateQuestResult.fail("Нельзя создать задание с самим собой.");
        }
        if (assignments.findActiveForUser(initiator).isPresent()) {
            return CreateQuestResult.fail("У вас уже есть активное задание. Сначала выполните его или откажитесь.");
        }
        if (assignments.findActiveForUser(partner).isPresent()) {
            return CreateQuestResult.fail("У выбранного участника уже есть активное задание. Попробуйте позже или выберите другого.");
        }
        List<QuestTaskEntity> candidates = tasks.findByDifficulty(difficulty);
        if (candidates.isEmpty()) {
            return CreateQuestResult.fail("В базе нет заданий для выбранной сложности.");
        }

        Set<Long> usedByInitiator = new HashSet<>(assignments.findTaskIdsEverUsedByUser(initiator));
        Set<Long> usedByPartner = new HashSet<>(assignments.findTaskIdsEverUsedByUser(partner));

        List<QuestTaskEntity> available = candidates.stream()
                .filter(t -> !usedByInitiator.contains(t.getId()) && !usedByPartner.contains(t.getId()))
                .toList();

        if (available.isEmpty()) {
            return CreateQuestResult.fail("Для выбранной сложности больше нет уникальных заданий для вашей пары. Попробуйте другую сложность.");
        }

        QuestTaskEntity chosen = available.get(ThreadLocalRandom.current().nextInt(available.size()));
        QuestAssignmentEntity assignment = new QuestAssignmentEntity(initiator, partner, chosen);
        QuestAssignmentEntity saved = assignments.save(assignment);
        return CreateQuestResult.ok(saved);
    }

    @Transactional
    public CompleteProofResult submitProof(UserEntity user, String fileId, ProofType type) {
        Optional<QuestAssignmentEntity> activeOpt = assignments.findActiveForUser(user);
        if (activeOpt.isEmpty()) return CompleteProofResult.fail("У вас нет активного задания.");

        QuestAssignmentEntity a = activeOpt.get();
        if (a.getStatus() != TaskStatus.ASSIGNED) return CompleteProofResult.fail("Это задание уже не принимает доказательства.");

        a.setProofFileId(fileId);
        a.setProofType(type);
        a.setProofSubmittedBy(user);
        a.setCompletedAt(Instant.now());
        a.setStatus(TaskStatus.COMPLETED_PENDING_REVIEW);
        assignments.save(a);
        return CompleteProofResult.ok(a);
    }

   @Transactional
    public Optional<QuestAssignmentEntity> approveAssignment(Long assignmentId) {
        QuestAssignmentEntity assignment = assignments.findById(assignmentId)
                .orElseThrow(() -> new EntityNotFoundException("Assignment not found"));
        if (assignment.getStatus() == TaskStatus.APPROVED) {
            Optional.empty();
        }
        assignment.setStatus(TaskStatus.APPROVED);
        assignment.setReviewedAt(Instant.now());
        Difficulty diff = assignment.getTask().getDifficulty();
        if (assignment.getUserA() != null) {
            userService.addPoints(assignment.getUserA().getId(), diff);
        }
        if (assignment.getUserB() != null) {
            userService.addPoints(assignment.getUserB().getId(), diff);
        }
        assignments.save(assignment);
        return Optional.of(assignment);
    }

    @Transactional
    public Optional<QuestAssignmentEntity> reject(long assignmentId) {
        Optional<QuestAssignmentEntity> opt = assignments.findById(assignmentId);
        if (opt.isEmpty()) return Optional.empty();
        QuestAssignmentEntity a = opt.get();
        if (a.getStatus() != TaskStatus.COMPLETED_PENDING_REVIEW) return Optional.of(a);
        a.setStatus(TaskStatus.REJECTED);
        a.setReviewedAt(Instant.now());
        return Optional.of(assignments.save(a));
    }

    @Transactional(readOnly = true)
    public long countAllAssignments() {
        return assignments.count();
    }

    @Transactional(readOnly = true)
    public long countByStatus(TaskStatus status) {
        return assignments.countByStatus(status);
    }

    @Transactional(readOnly = true)
    public List<QuestAssignmentEntity> pendingReview() {
        return assignments.findByStatusOrderByCreatedAtDesc(TaskStatus.COMPLETED_PENDING_REVIEW);
    }

    @Transactional(readOnly = true)
    public List<UserQuestPartnerEntity> topPartnersFor(UserEntity user) {
        return partners.findByUserOrderByCompletedTogetherCountDesc(user);
    }

    private void upsertPartnerStat(UserEntity user, UserEntity partner) {
        UserQuestPartnerEntity rel = partners.findByUserAndPartner(user, partner).orElseGet(() -> new UserQuestPartnerEntity(user, partner));
        rel.incrementCompletedTogetherCount();
        partners.save(rel);
    }

    public record CreateQuestResult(boolean ok, String error, QuestAssignmentEntity assignment) {
        public static CreateQuestResult ok(QuestAssignmentEntity a) {
            return new CreateQuestResult(true, null, a);
        }

        public static CreateQuestResult fail(String msg) {
            return new CreateQuestResult(false, msg, null);
        }
    }

    public record CompleteProofResult(boolean ok, String error, QuestAssignmentEntity assignment) {
        public static CompleteProofResult ok(QuestAssignmentEntity a) {
            return new CompleteProofResult(true, null, a);
        }

        public static CompleteProofResult fail(String msg) {
            return new CompleteProofResult(false, msg, null);
        }
    }
    public Optional<QuestAssignmentEntity> findFirstPending() {
        return assignments.findFirstByStatusOrderByCreatedAtAsc(TaskStatus.COMPLETED_PENDING_REVIEW);
    }
}

