package com.timesteal.smp.storage.model;

import java.util.UUID;

/**
 * Projection used by the Revive GUI. {@code bannedAt} is the last_seen value at
 * elimination time (the schema intentionally stores no separate banned_at column).
 */
public record BannedPlayer(UUID uuid, String username, String reason, long bannedAt) {
}
