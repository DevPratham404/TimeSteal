package com.timesteal.smp.storage.model;

/**
 * Why a player's timer changed or ended. Used for messages and audit logs.
 */
public enum DeathCause {
    PVP("PvP"),
    ENVIRONMENT("Environment"),
    COMBAT_LOG("Combat Logout"),
    OFFLINE_DRAIN("Offline Drain"),
    ZERO_TIME("Time Expired");

    private final String label;

    DeathCause(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
