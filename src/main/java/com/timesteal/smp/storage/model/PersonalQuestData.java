package com.timesteal.smp.storage.model;

import java.util.UUID;

/**
 * Persisted row for a player's single active personal contract.
 */
public final class PersonalQuestData {

    private final UUID uuid;
    private final String questId;
    private final long assignedAt;
    private final long expiresAt;
    private int progress;
    private final int target;
    private boolean completed;
    private String stateData;

    public PersonalQuestData(UUID uuid,
                             String questId,
                             long assignedAt,
                             long expiresAt,
                             int progress,
                             int target,
                             boolean completed,
                             String stateData) {
        this.uuid = uuid;
        this.questId = questId;
        this.assignedAt = assignedAt;
        this.expiresAt = expiresAt;
        this.progress = progress;
        this.target = target;
        this.completed = completed;
        this.stateData = stateData;
    }

    public UUID uuid() {
        return uuid;
    }

    public String questId() {
        return questId;
    }

    public long assignedAt() {
        return assignedAt;
    }

    public long expiresAt() {
        return expiresAt;
    }

    public boolean expired(long now) {
        return now >= expiresAt;
    }

    public int progress() {
        return progress;
    }

    public void progress(int progress) {
        this.progress = progress;
    }

    public int target() {
        return target;
    }

    public boolean completed() {
        return completed;
    }

    public void completed(boolean completed) {
        this.completed = completed;
    }

    public String stateData() {
        return stateData;
    }

    public void stateData(String stateData) {
        this.stateData = stateData;
    }
}
