package com.example.eventmanager.telegram;

public class UserSession {
    private boolean awaitingQr = false;
    private PendingDifficulty pendingDifficulty;
    private boolean awaitingProof = false;
    private boolean awaitingNewTaskText = false;
    private String newTaskText;

    public boolean isAwaitingQr() {
        return awaitingQr;
    }

    public void setAwaitingQr(boolean awaitingQr) {
        this.awaitingQr = awaitingQr;
    }

    public PendingDifficulty getPendingDifficulty() {
        return pendingDifficulty;
    }

    public void setPendingDifficulty(PendingDifficulty pendingDifficulty) {
        this.pendingDifficulty = pendingDifficulty;
    }

    public boolean isAwaitingProof() {
        return awaitingProof;
    }

    public void setAwaitingProof(boolean awaitingProof) {
        this.awaitingProof = awaitingProof;
    }

    public void clearAwaitingProof() {
        this.awaitingProof = false;
    }

    public void clearPending() {
        this.awaitingQr = false;
        this.pendingDifficulty = null;
    }

    public boolean isAwaitingNewTaskText() {
        return awaitingNewTaskText;
    }

    public void setAwaitingNewTaskText(boolean awaitingNewTaskText) {
        this.awaitingNewTaskText = awaitingNewTaskText;
    }

    public String getNewTaskText() {
        return newTaskText;
    }

    public void setNewTaskText(String newTaskText) {
        this.newTaskText = newTaskText;
    }

    public record PendingDifficulty(PendingDifficultyType type, String targetUsername) {
        public static PendingDifficulty qr(String targetUsername) {
            return new PendingDifficulty(PendingDifficultyType.QR, targetUsername);
        }

        public static PendingDifficulty random(String targetUsername) {
            return new PendingDifficulty(PendingDifficultyType.RANDOM, targetUsername);
        }
    }

    public enum PendingDifficultyType {
        QR,
        RANDOM
    }
}

