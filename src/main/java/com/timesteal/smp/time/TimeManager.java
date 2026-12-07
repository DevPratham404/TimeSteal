package com.timesteal.smp.time;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.hud.HudManager;
import com.timesteal.smp.storage.Storage;
import com.timesteal.smp.storage.model.DeathCause;
import com.timesteal.smp.storage.model.PlayerTimeData;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;

/**
 * Core time economy.
 *
 * Threading contract:
 *  - async task: decrement cached timers only (thread-safe PlayerTimeData), enqueue main work
 *  - main task: HUD + elimination effects/kicks
 *  - storage: always async (except shutdown flush)
 */
public final class TimeManager {

    private final TimeStealSMPPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final Storage storage;
    private final HudManager hud;

    private final Map<UUID, PlayerTimeData> cache = new ConcurrentHashMap<>();
    private final Set<UUID> online = ConcurrentHashMap.newKeySet();
    private final Set<UUID> eliminationScheduled = ConcurrentHashMap.newKeySet();

    private BukkitTask tickTask;
    private BukkitTask hudTask;
    private BukkitTask saveTask;
    private boolean flashPhase;
    private volatile boolean running;

    public TimeManager(TimeStealSMPPlugin plugin,
                       ConfigManager config,
                       Messages messages,
                       Storage storage,
                       HudManager hud) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.storage = storage;
        this.hud = hud;
    }

    // ── lifecycle ───────────────────────────────────────────────────────────

    public void start() {
        if (running) {
            return;
        }
        running = true;
        long saveTicks = Math.max(200L, config.saveIntervalSeconds() * 20L);
        this.tickTask = Bukkit.getScheduler().runTaskTimerAsynchronously(
                plugin, this::asyncTick, 20L, 20L);
        this.hudTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::mainTick, 20L, 20L);
        this.saveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(
                plugin, this::saveOnline, saveTicks, saveTicks);
    }

    public void shutdown() {
        running = false;
        if (tickTask != null) {
            tickTask.cancel();
        }
        if (hudTask != null) {
            hudTask.cancel();
        }
        if (saveTask != null) {
            saveTask.cancel();
        }
        long now = System.currentTimeMillis();
        List<PlayerTimeData> all = new ArrayList<>(cache.values());
        for (PlayerTimeData data : all) {
            if (online.contains(data.uuid())) {
                data.lastSeen(now);
                data.online(false);
            }
        }
        storage.savePlayersNow(all);
        online.clear();
        hud.shutdown();
    }

    // ── login gate (AsyncPlayerPreLoginEvent) ──────────────────────────────

    public LoginResult prepareLogin(UUID uuid, String username) {
        long now = System.currentTimeMillis();
        PlayerTimeData data = cache.get(uuid);

        if (data == null) {
            try {
                Optional<PlayerTimeData> loaded = storage.loadPlayer(uuid, username)
                        .get(10, TimeUnit.SECONDS);
                if (loaded.isPresent()) {
                    data = loaded.get();
                } else {
                    data = PlayerTimeData.newPlayer(uuid, username, config.startingTimeSeconds(), now);
                    storage.savePlayer(data);
                }
                cache.put(uuid, data);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                plugin.getLogger().log(Level.SEVERE, "Interrupted while loading " + uuid, exception);
                return LoginResult.deny(Component.text(
                        "TimestealSMP storage is unavailable. Please try again."));
            } catch (ExecutionException | TimeoutException exception) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load " + uuid, exception);
                return LoginResult.deny(Component.text(
                        "TimestealSMP storage is unavailable. Please try again."));
            }
        }

        data.username(username);

        if (data.banned()) {
            return LoginResult.deny(messages.component("death.banned-kick", Map.of(
                    "reason", data.banReason() == null ? "Time expired" : data.banReason())));
        }

        // Offline drain: 25% speed, elapsed capped, graceful when last_seen is missing.
        long lastSeen = data.lastSeen();
        if (!data.eliminated() && lastSeen > 0) {
            long elapsedMillis = Math.max(0L, now - lastSeen);
            long capMillis = config.offlineDrainMaxHours() * 3_600_000L;
            elapsedMillis = Math.min(elapsedMillis, capMillis);
            long drainSeconds = (long) Math.floor(
                    (elapsedMillis / 1000.0) * config.offlineDrainMultiplier());
            if (drainSeconds > 0) {
                data.removeTime(drainSeconds);
                if (data.timeSeconds() <= 0) {
                    banOffline(data, DeathCause.OFFLINE_DRAIN, now);
                    return LoginResult.deny(messages.component("death.eliminated-kick", Map.of(
                            "cause", DeathCause.OFFLINE_DRAIN.label())));
                }
            }
        }

        data.lastSeen(now);
        data.resetEliminated();
        return LoginResult.permit();
    }

    // ── join / quit ─────────────────────────────────────────────────────────

    public void handleJoin(Player player) {
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        PlayerTimeData data = cache.get(uuid);
        if (data == null) {
            data = PlayerTimeData.newPlayer(uuid, player.getName(), config.startingTimeSeconds(), now);
            cache.put(uuid, data);
            storage.savePlayer(data);
        }
        data.username(player.getName());
        data.online(true);
        data.lastSeen(now);
        if (data.timeSeconds() > 0) {
            data.resetEliminated();
        }
        online.add(uuid);
        hud.addPlayer(player);
        hud.update(player, data.timeSeconds(), flashPhase);
        player.sendMessage(messages.prefixed("time.balance", Map.of(
                "time", TimeFormatter.format(data.timeSeconds()))));
        player.sendMessage(messages.prefixed("join.tip", Map.of()));

        if (data.timeSeconds() <= 0) {
            scheduleElimination(uuid, DeathCause.ZERO_TIME);
        }
        if (data.banned()) {
            player.kick(messages.component("death.banned-kick", Map.of(
                    "reason", data.banReason() == null ? "Time expired" : data.banReason())));
        }
    }

    public void handleQuit(Player player) {
        UUID uuid = player.getUniqueId();
        online.remove(uuid);
        PlayerTimeData data = cache.get(uuid);
        if (data == null) {
            return;
        }
        data.online(false);
        data.lastSeen(System.currentTimeMillis());
        hud.removePlayer(player);
        storage.savePlayer(data);
    }

    // ── ticking ─────────────────────────────────────────────────────────────

    private void asyncTick() {
        if (!running) {
            return;
        }
        for (UUID uuid : online) {
            PlayerTimeData data = cache.get(uuid);
            if (data == null || data.banned()) {
                continue;
            }
            long remaining = data.decrement();
            if (remaining <= 0 && eliminationScheduled.add(uuid)) {
                if (plugin.isEnabled()) {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        eliminationScheduled.remove(uuid);
                        eliminate(uuid, DeathCause.ZERO_TIME);
                    });
                }
            }
        }
    }

    private void mainTick() {
        if (!running) {
            return;
        }
        flashPhase = !flashPhase;
        for (UUID uuid : online) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline()) {
                continue;
            }
            PlayerTimeData data = cache.get(uuid);
            if (data != null) {
                hud.update(player, data.timeSeconds(), flashPhase);
            }
        }
    }

    private void saveOnline() {
        long now = System.currentTimeMillis();
        List<PlayerTimeData> snapshot = new ArrayList<>();
        for (UUID uuid : online) {
            PlayerTimeData data = cache.get(uuid);
            if (data == null || data.banned()) {
                continue;
            }
            data.lastSeen(now);
            snapshot.add(data);
        }
        if (!snapshot.isEmpty()) {
            storage.savePlayers(snapshot);
        }
    }

    // ── elimination ─────────────────────────────────────────────────────────

    private void banOffline(PlayerTimeData data, DeathCause cause, long now) {
        data.timeSeconds(0L);
        data.banned(true);
        data.banReason(cause.label());
        data.lastSeen(now);
        data.online(false);
        online.remove(data.uuid());
        if (data.markEliminated()) {
            storage.updateBan(data.uuid(), data.username(), true, cause.label(), 0L, now);
            if (plugin.isEnabled()) {
                Bukkit.getScheduler().runTask(plugin, () -> Bukkit.broadcast(
                        messages.prefixed("death.eliminated-broadcast", Map.of(
                                "player", data.username(),
                                "cause", cause.label()))));
            }
        }
    }

    public void eliminate(UUID uuid, DeathCause cause) {
        PlayerTimeData data = cache.get(uuid);
        if (data == null || !data.markEliminated()) {
            return;
        }

        long now = System.currentTimeMillis();
        data.timeSeconds(0L);
        data.banned(true);
        data.banReason(cause.label());
        data.lastSeen(now);
        data.online(false);
        online.remove(uuid);
        eliminationScheduled.remove(uuid);

        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            if (config.eliminationLightning()) {
                player.getWorld().strikeLightningEffect(player.getLocation());
            }
            if (config.eliminationSound()) {
                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                    onlinePlayer.playSound(onlinePlayer.getLocation(),
                            Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 0.7f);
                }
            }
            hud.removePlayer(player);
            Bukkit.broadcast(messages.prefixed("death.eliminated-broadcast", Map.of(
                    "player", player.getName(),
                    "cause", cause.label())));
            player.kick(messages.component("death.eliminated-kick", Map.of(
                    "cause", cause.label())));
        } else {
            Bukkit.broadcast(messages.prefixed("death.eliminated-broadcast", Map.of(
                    "player", data.username(),
                    "cause", cause.label())));
        }

        storage.updateBan(uuid, data.username(), true, cause.label(), 0L, now);
        plugin.getLogger().info("Eliminated " + data.username() + " (" + cause.label() + ").");
    }

    private void scheduleElimination(UUID uuid, DeathCause cause) {
        if (!eliminationScheduled.add(uuid)) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            eliminationScheduled.remove(uuid);
            eliminate(uuid, cause);
        });
    }

    // ── death handling (main thread) ───────────────────────────────────────

    /**
     * Applies a PvP (or combat-logout) death. The victim always loses the computed
     * steal when {@code applySteal} is true; the killer only gains it if online/cached.
     * Anti-farm is decided by the caller (CombatManager).
     */
    public void handlePvpDeath(Player victim, Player killer, boolean applySteal, DeathCause cause) {
        if (victim == null) {
            return;
        }
        PlayerTimeData victimData = cache.get(victim.getUniqueId());
        if (victimData == null) {
            return;
        }

        long now = System.currentTimeMillis();
        victimData.incrementDeaths();

        long remaining = victimData.timeSeconds();
        long rawSteal = (long) Math.floor(remaining * config.stealPercent());
        long steal = Math.max(config.minStealSeconds(), Math.min(config.maxStealSeconds(), rawSteal));
        steal = Math.min(steal, remaining);
        if (!applySteal) {
            steal = 0L;
        }

        if (steal > 0L) {
            victimData.removeTime(steal);
            if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
                PlayerTimeData killerData = cache.get(killer.getUniqueId());
                if (killerData != null) {
                    killerData.addTime(steal);
                    killerData.addStolen(steal);
                    killerData.lastSeen(now);
                    storage.savePlayer(killerData);
                    refreshHud(killer);
                }
                killer.sendMessage(messages.prefixed("combat.steal", Map.of(
                        "time", TimeFormatter.format(steal),
                        "victim", victim.getName())));
            }
            victim.sendMessage(messages.prefixed("combat.stolen-from", Map.of(
                    "killer", killer == null ? cause.label() : killer.getName(),
                    "time", TimeFormatter.format(steal))));
        } else if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
            String key = remaining <= 0L ? "combat.no-steal-zero" : "combat.no-steal-cooldown";
            killer.sendMessage(messages.prefixed(key, Map.of("victim", victim.getName())));
        }

        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
            victim.sendMessage(messages.prefixed("death.pvp-killed", Map.of(
                    "killer", killer.getName())));
        }

        victimData.lastSeen(now);
        storage.savePlayer(victimData);
        refreshHud(victim);

        if (victimData.timeSeconds() <= 0L) {
            eliminate(victim.getUniqueId(), cause);
        }
    }

    public void handleEnvironmentDeath(Player victim) {
        if (victim == null) {
            return;
        }
        PlayerTimeData data = cache.get(victim.getUniqueId());
        if (data == null) {
            return;
        }

        long now = System.currentTimeMillis();
        data.incrementDeaths();
        long burned = data.removeTime(config.environmentPenaltySeconds());
        victim.sendMessage(messages.prefixed("death.environment", Map.of(
                "time", TimeFormatter.format(burned))));
        data.lastSeen(now);
        storage.savePlayer(data);
        refreshHud(victim);

        if (data.timeSeconds() <= 0L) {
            eliminate(victim.getUniqueId(), DeathCause.ENVIRONMENT);
        }
    }

    public void refreshHud(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        PlayerTimeData data = cache.get(player.getUniqueId());
        if (data != null) {
            hud.update(player, data.timeSeconds(), flashPhase);
        }
    }

    // ── time mutation API (main thread unless noted) ───────────────────────

    public PlayerTimeData data(UUID uuid) {
        return cache.get(uuid);
    }

    public boolean isOnline(UUID uuid) {
        return online.contains(uuid);
    }

    public Set<UUID> onlineIds() {
        return Set.copyOf(online);
    }

    public List<PlayerTimeData> onlineSnapshot() {
        List<PlayerTimeData> result = new ArrayList<>();
        for (UUID uuid : online) {
            PlayerTimeData data = cache.get(uuid);
            if (data != null) {
                result.add(data);
            }
        }
        return result;
    }

    public long timeSeconds(UUID uuid) {
        PlayerTimeData data = cache.get(uuid);
        return data == null ? -1L : data.timeSeconds();
    }

    public long addTime(UUID uuid, long seconds) {
        PlayerTimeData data = cache.get(uuid);
        if (data == null || seconds <= 0) {
            return -1L;
        }
        long value = data.addTime(seconds);
        if (value > 0) {
            data.resetEliminated();
        }
        data.lastSeen(System.currentTimeMillis());
        storage.savePlayer(data);
        return value;
    }

    public long removeTime(UUID uuid, long seconds) {
        PlayerTimeData data = cache.get(uuid);
        if (data == null || seconds <= 0) {
            return -1L;
        }
        long removed = data.removeTime(seconds);
        data.lastSeen(System.currentTimeMillis());
        storage.savePlayer(data);
        return removed;
    }

    public void setTime(UUID uuid, long seconds) {
        PlayerTimeData data = cache.get(uuid);
        if (data == null) {
            return;
        }
        data.timeSeconds(Math.max(0L, seconds));
        if (seconds > 0) {
            data.resetEliminated();
        }
        data.lastSeen(System.currentTimeMillis());
        storage.savePlayer(data);
    }

    public void setTime(PlayerTimeData data, long seconds) {
        if (data == null) {
            return;
        }
        data.timeSeconds(Math.max(0L, seconds));
        if (seconds > 0) {
            data.resetEliminated();
        }
    }

    public void unban(UUID uuid, String username, long seconds) {
        long now = System.currentTimeMillis();
        PlayerTimeData data = cache.get(uuid);
        if (data != null) {
            data.banned(false);
            data.banReason(null);
            data.timeSeconds(Math.max(0L, seconds));
            data.lastSeen(now);
            data.resetEliminated();
        }
        storage.updateBan(uuid, username, false, null, Math.max(0L, seconds), now);
    }

    public void saveAsync(PlayerTimeData data) {
        if (data != null) {
            storage.savePlayer(data);
        }
    }

    public void saveAllAsync(Collection<PlayerTimeData> players) {
        storage.savePlayers(players);
    }

    public void broadcast(Component component) {
        Bukkit.broadcast(component);
    }

    public HudManager hud() {
        return hud;
    }

    /** Outcome of the async pre-login gate. */
    public record LoginResult(boolean allowed, Component kickMessage) {
        public static LoginResult permit() {
            return new LoginResult(true, Component.empty());
        }

        public static LoginResult deny(Component message) {
            return new LoginResult(false, message);
        }
    }
}
