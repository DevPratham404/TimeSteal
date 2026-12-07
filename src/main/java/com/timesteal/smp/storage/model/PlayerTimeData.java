package com.timesteal.smp.storage.model;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe in-memory representation of a players row.
 * Timer arithmetic may happen on the async tick thread; all UI/DB work is main/async
 * as documented in 02_ARCHITECTURE_AND_SCHEMA.md.
 */
public final class PlayerTimeData {

    private final UUID uuid;
    private volatile String username;
    private final AtomicLong timeSeconds;
    private volatile boolean banned;
    private volatile String banReason;
    private volatile long lastSeen;
    private volatile long totalStolen;
    private volatile int deaths;
    private volatile boolean online;
    private final AtomicBoolean eliminated = new AtomicBoolean(false);

    public PlayerTimeData(UUID uuid,
                          String username,
                          long timeSeconds,
                          boolean banned,
                          String banReason,
                          long lastSeen,
                          long totalStolen,
                          int deaths) {
        this.uuid = uuid;
        this.username = username == null ? "" : username;
        this.timeSeconds = new AtomicLong(Math.max(0L, timeSeconds));
        this.banned = banned;
        this.banReason = banReason;
        this.lastSeen = lastSeen;
        this.totalStolen = Math.max(0L, totalStolen);
        this.deaths = Math.max(0, deaths);
    }

    public static PlayerTimeData newPlayer(UUID uuid, String username, long startingSeconds, long now) {
        return new PlayerTimeData(uuid, username, startingSeconds, false, null, now, 0L, 0);
    }

    public UUID uuid() {
        return uuid;
    }

    public String username() {
        return username;
    }

    public void username(String username) {
        this.username = username == null ? "" : username;
    }

    public long timeSeconds() {
        return timeSeconds.get();
    }

    public void timeSeconds(long value) {
        timeSeconds.set(Math.max(0L, value));
    }

    public long addTime(long seconds) {
        if (seconds <= 0) {
            return timeSeconds.get();
        }
        return timeSeconds.updateAndGet(current -> {
            if (current > Long.MAX_VALUE - seconds) {
                return Long.MAX_VALUE;
            }
            return current + seconds;
        });
    }

    /**
     * Removes up to {@code seconds} and returns how much was actually removed.
     */
    public long removeTime(long seconds) {
        if (seconds <= 0) {
            return 0L;
        }
        long before = timeSeconds.getAndUpdate(current -> Math.max(0L, current - seconds));
        return Math.min(before, seconds);
    }

    /** Decrements by one second; returns the new value. */
    public long decrement() {
        return timeSeconds.updateAndGet(current -> current > 0 ? current - 1 : 0);
    }

    public boolean banned() {
        return banned;
    }

    public void banned(boolean banned) {
        this.banned = banned;
    }

    public String banReason() {
        return banReason;
    }

    public void banReason(String banReason) {
        this.banReason = banReason;
    }

    public long lastSeen() {
        return lastSeen;
    }

    public void lastSeen(long lastSeen) {
        this.lastSeen = lastSeen;
    }

    public long totalStolen() {
        return totalStolen;
    }

    public void addStolen(long amount) {
        if (amount > 0) {
            this.totalStolen += amount;
        }
    }

    public int deaths() {
        return deaths;
    }

    public void incrementDeaths() {
        this.deaths++;
    }

    public boolean online() {
        return online;
    }

    public void online(boolean online) {
        this.online = online;
    }

    /** One-shot guard so lightning/broadcast/kick only happen once. */
    public boolean markEliminated() {
        return eliminated.compareAndSet(false, true);
    }

    public boolean eliminated() {
        return eliminated.get();
    }

    /** Called on join/revive so a previously eliminated player can be eliminated again later. */
    public void resetEliminated() {
        eliminated.set(false);
    }
}
