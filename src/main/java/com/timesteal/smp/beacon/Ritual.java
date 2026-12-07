package com.timesteal.smp.beacon;

import org.bukkit.Location;

import java.util.UUID;

/**
 * Immutable ritual state. Progress is derived from epoch millis.
 */
public final class Ritual {

    public enum Type {
        SELF,
        REVIVE
    }

    private final UUID owner;
    private final Type type;
    private final UUID targetId;
    private final String targetName;
    private final Location beacon;
    private final long startedAt;
    private final long endsAt;

    public Ritual(UUID owner,
                  Type type,
                  UUID targetId,
                  String targetName,
                  Location beacon,
                  long startedAt,
                  long endsAt) {
        this.owner = owner;
        this.type = type;
        this.targetId = targetId;
        this.targetName = targetName;
        this.beacon = beacon;
        this.startedAt = startedAt;
        this.endsAt = endsAt;
    }

    public UUID owner() {
        return owner;
    }

    public Type type() {
        return type;
    }

    public UUID targetId() {
        return targetId;
    }

    public String targetName() {
        return targetName;
    }

    public Location beacon() {
        return beacon;
    }

    public long startedAt() {
        return startedAt;
    }

    public long endsAt() {
        return endsAt;
    }

    public long remainingMillis(long now) {
        return Math.max(0L, endsAt - now);
    }

    public long remainingSeconds(long now) {
        return (remainingMillis(now) + 999L) / 1000L;
    }

    public int percent(long now) {
        long total = Math.max(1L, endsAt - startedAt);
        long elapsed = Math.max(0L, Math.min(total, now - startedAt));
        return (int) (elapsed * 100L / total);
    }
}
