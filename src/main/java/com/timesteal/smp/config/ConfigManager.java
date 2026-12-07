package com.timesteal.smp.config;

import com.timesteal.smp.TimeStealSMPPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Optional;

/**
 * Typed access to config.yml with defensive defaults. All values are validated
 * so a malformed config can never produce negative timers or divide-by-zero.
 */
public final class ConfigManager {

    private final TimeStealSMPPlugin plugin;

    public ConfigManager(TimeStealSMPPlugin plugin) {
        this.plugin = plugin;
        plugin.saveDefaultConfig();
    }

    public FileConfiguration raw() {
        return plugin.getConfig();
    }

    public void reload() {
        plugin.reloadConfig();
    }

    private long getLong(String path, long def) {
        long value = raw().getLong(path, def);
        return value;
    }

    private int getInt(String path, int def) {
        return raw().getInt(path, def);
    }

    private double getDouble(String path, double def) {
        double value = raw().getDouble(path, def);
        return Double.isFinite(value) ? value : def;
    }

    private boolean getBoolean(String path, boolean def) {
        return raw().getBoolean(path, def);
    }

    // ── core ────────────────────────────────────────────────────────────────

    public long startingTimeSeconds() {
        return Math.max(1L, getLong("starting-time-seconds", 86_400L));
    }

    public long saveIntervalSeconds() {
        return Math.max(10L, getLong("save-interval-seconds", 300L));
    }

    public double offlineDrainMultiplier() {
        double v = getDouble("offline-drain-multiplier", 0.25);
        return Math.max(0.0, Math.min(1.0, v));
    }

    public long offlineDrainMaxHours() {
        return Math.max(1L, getLong("offline-drain-max-hours", 168L));
    }

    // ── storage ─────────────────────────────────────────────────────────────

    public String storageType() {
        String type = raw().getString("storage.type", "sqlite");
        return type == null ? "sqlite" : type.trim().toLowerCase();
    }

    public String mysqlHost() {
        return raw().getString("storage.mysql.host", "localhost");
    }

    public int mysqlPort() {
        return getInt("storage.mysql.port", 3306);
    }

    public String mysqlDatabase() {
        return raw().getString("storage.mysql.database", "timesteal");
    }

    public String mysqlUsername() {
        return raw().getString("storage.mysql.username", "root");
    }

    public String mysqlPassword() {
        return raw().getString("storage.mysql.password", "");
    }

    public int mysqlPoolSize() {
        return Math.max(2, getInt("storage.mysql.pool-size", 10));
    }

    public boolean mysqlUseSsl() {
        return raw().getBoolean("storage.mysql.use-ssl", false);
    }

    // ── HUD ─────────────────────────────────────────────────────────────────

    public boolean actionbarEnabled() {
        return getBoolean("hud.actionbar-enabled", true);
    }

    public boolean nametagEnabled() {
        return getBoolean("hud.nametag-enabled", true);
    }

    public long flashUnderSeconds() {
        return Math.max(1L, getLong("hud.flash-under-seconds", 7_200L));
    }

    public long yellowUnderSeconds() {
        return Math.max(flashUnderSeconds(), getLong("hud.yellow-under-seconds", 43_200L));
    }

    // ── combat ──────────────────────────────────────────────────────────────

    public int combatTagSeconds() {
        return Math.max(1, getInt("combat.tag-seconds", 30));
    }

    public double stealPercent() {
        double v = getDouble("combat.steal-percent", 0.20);
        return Math.max(0.0, Math.min(1.0, v));
    }

    public long minStealSeconds() {
        return Math.max(0L, getLong("combat.min-steal-seconds", 3_600L));
    }

    public long maxStealSeconds() {
        return Math.max(minStealSeconds(), getLong("combat.max-steal-seconds", 21_600L));
    }

    public int antiFarmHours() {
        return Math.max(0, getInt("combat.anti-farm-hours", 2));
    }

    public long antiFarmMillis() {
        return antiFarmHours() * 3_600_000L;
    }

    // ── death / elimination ─────────────────────────────────────────────────

    public long environmentPenaltySeconds() {
        return Math.max(0L, getLong("death.environment-penalty-seconds", 7_200L));
    }

    public boolean eliminationLightning() {
        return getBoolean("elimination.lightning-effect", true);
    }

    public boolean eliminationSound() {
        return getBoolean("elimination.global-sound", true);
    }

    // ── items ───────────────────────────────────────────────────────────────

    public int minWithdrawHours() {
        return Math.max(1, getInt("items.time-bottle.min-withdraw-hours", 1));
    }

    public long withdrawMinRemainingSeconds() {
        return Math.max(0L, getLong("items.time-bottle.min-remaining-seconds", 3_600L));
    }

    public long chronoTransferSeconds() {
        return Math.max(1L, getLong("items.chrono-vial.transfer-seconds", 7_200L));
    }

    public boolean timestoneGlow() {
        return getBoolean("items.timestone.glow", true);
    }

    public long timestoneWithdrawSeconds() {
        return Math.max(3_600L, getLong("items.timestone.withdraw-seconds", 21_600L));
    }

    public boolean timestoneShardGlow() {
        return getBoolean("items.timestone-shard.glow", true);
    }

    public boolean chronoVialGlow() {
        return getBoolean("items.chrono-vial.glow", true);
    }

    public boolean timeBottleGlow() {
        return getBoolean("items.time-bottle.glow", false);
    }

    // ── beacon ──────────────────────────────────────────────────────────────

    public String beaconWorldName() {
        return raw().getString("beacon.world", "");
    }

    public boolean isBeaconConfigured() {
        String world = beaconWorldName();
        return world != null && !world.isBlank();
    }

    public Optional<Location> beaconLocation() {
        if (!isBeaconConfigured()) {
            return Optional.empty();
        }
        World world = Bukkit.getWorld(beaconWorldName());
        if (world == null) {
            return Optional.empty();
        }
        return Optional.of(new Location(
                world,
                getInt("beacon.x", 0) + 0.5,
                getInt("beacon.y", 0),
                getInt("beacon.z", 0) + 0.5));
    }

    public void setBeacon(Location location) {
        raw().set("beacon.world", location.getWorld() == null ? "" : location.getWorld().getName());
        raw().set("beacon.x", location.getBlockX());
        raw().set("beacon.y", location.getBlockY());
        raw().set("beacon.z", location.getBlockZ());
        plugin.saveConfig();
    }

    public int ritualSeconds() {
        return Math.max(1, getInt("beacon.ritual-seconds", 15));
    }

    public double ritualRadius() {
        return Math.max(1.0, getDouble("beacon.radius", 10.0));
    }

    public double ritualWarnRadius() {
        return Math.max(1.0, getDouble("beacon.warn-radius", 100.0));
    }

    public long beaconSelfBoostSeconds() {
        return Math.max(1L, getLong("beacon.self-boost-seconds", 21_600L));
    }

    public long beaconReviveTimeSeconds() {
        return Math.max(1L, getLong("beacon.revive-time-seconds", 21_600L));
    }

    public int ritualParticleIntervalTicks() {
        return Math.max(1, getInt("beacon.particle-interval-ticks", 5));
    }

    public boolean beaconIdleParticles() {
        return getBoolean("beacon.idle-particles", true);
    }

    // ── quests ──────────────────────────────────────────────────────────────

    public boolean globalQuestsEnabled() {
        return getBoolean("quests.global.enabled", true);
    }

    public int globalQuestIntervalMinutes() {
        return Math.max(1, getInt("quests.global.interval-minutes", 60));
    }

    public boolean personalQuestsEnabled() {
        return getBoolean("quests.personal.enabled", true);
    }

    public int personalQuestIntervalMinutes() {
        return Math.max(1, getInt("quests.personal.interval-minutes", 240));
    }

    public long personalQuestRewardSeconds() {
        return Math.max(0L, getLong("quests.personal.reward-seconds", 3_600L));
    }

    public int personalCheckIntervalSeconds() {
        return Math.max(10, getInt("quests.personal.check-interval-seconds", 60));
    }
}
