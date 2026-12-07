package com.timesteal.smp.combat;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.storage.Storage;
import com.timesteal.smp.storage.model.DeathCause;
import com.timesteal.smp.time.TimeManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 30-second combat tags, last-attacker tracking, anti-farm pair cooldowns, and
 * combat-logout death handling. All Bukkit access here is main-thread only.
 */
public final class CombatManager {

    private final TimeStealSMPPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final Storage storage;
    private final TimeManager timeManager;

    private final Map<UUID, CombatTag> tags = new ConcurrentHashMap<>();
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();
    private BukkitTask cleanupTask;

    public CombatManager(TimeStealSMPPlugin plugin,
                         ConfigManager config,
                         Messages messages,
                         Storage storage,
                         TimeManager timeManager) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.storage = storage;
        this.timeManager = timeManager;
    }

    public void start() {
        this.cleanupTask = Bukkit.getScheduler().runTaskTimer(plugin, this::cleanup, 20L, 20L);
        storage.loadCooldowns().thenAccept(loaded -> {
            cooldowns.putAll(loaded);
            plugin.getLogger().info("Loaded " + loaded.size() + " PvP steal cooldowns.");
        }).exceptionally(throwable -> {
            plugin.getLogger().warning("Could not load steal cooldowns: " + throwable.getMessage());
            return null;
        });
    }

    public void shutdown() {
        if (cleanupTask != null) {
            cleanupTask.cancel();
            cleanupTask = null;
        }
    }

    // ── tagging ─────────────────────────────────────────────────────────────

    public void tag(Player attacker, Player victim) {
        long now = System.currentTimeMillis();
        long expiresAt = now + config.combatTagSeconds() * 1000L;
        boolean attackerAlreadyTagged = isTagged(attacker.getUniqueId());
        boolean victimAlreadyTagged = isTagged(victim.getUniqueId());

        tags.put(attacker.getUniqueId(), new CombatTag(victim.getUniqueId(), expiresAt));
        tags.put(victim.getUniqueId(), new CombatTag(attacker.getUniqueId(), expiresAt));

        if (!attackerAlreadyTagged) {
            attacker.sendMessage(messages.prefixed("combat.tagged", Map.of(
                    "seconds", String.valueOf(config.combatTagSeconds()))));
        }
        if (!victimAlreadyTagged) {
            victim.sendMessage(messages.prefixed("combat.tagged", Map.of(
                    "seconds", String.valueOf(config.combatTagSeconds()))));
        }
    }

    public boolean isTagged(UUID uuid) {
        CombatTag tag = tags.get(uuid);
        return tag != null && tag.expiresAt() > System.currentTimeMillis();
    }

    public Optional<UUID> lastAttacker(UUID uuid) {
        CombatTag tag = tags.get(uuid);
        if (tag == null || tag.expiresAt() <= System.currentTimeMillis()) {
            return Optional.empty();
        }
        return Optional.of(tag.attacker());
    }

    public void clear(UUID uuid) {
        tags.remove(uuid);
    }

    private void cleanup() {
        long now = System.currentTimeMillis();
        List<UUID> expired = new ArrayList<>();
        tags.entrySet().removeIf(entry -> {
            if (entry.getValue().expiresAt() <= now) {
                expired.add(entry.getKey());
                return true;
            }
            return false;
        });
        for (UUID uuid : expired) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                player.sendMessage(messages.prefixed("combat.tag-ended", Map.of()));
            }
        }
        long cutoff = now - config.antiFarmMillis() * 4L;
        cooldowns.entrySet().removeIf(entry -> entry.getValue() < cutoff);
    }

    // ── anti-farm ───────────────────────────────────────────────────────────

    public boolean canSteal(Player killer, Player victim) {
        String key = key(killer.getUniqueId(), victim.getUniqueId());
        Long last = cooldowns.get(key);
        if (last == null) {
            return true;
        }
        return System.currentTimeMillis() - last >= config.antiFarmMillis();
    }

    public void recordPvpKill(Player killer, Player victim) {
        long now = System.currentTimeMillis();
        cooldowns.put(key(killer.getUniqueId(), victim.getUniqueId()), now);
        storage.saveCooldown(killer.getUniqueId(), victim.getUniqueId(), now);
    }

    private String key(UUID killer, UUID victim) {
        return killer + ":" + victim;
    }

    // ── combat logout ───────────────────────────────────────────────────────

    /**
     * @return true when the quitting player was combat-tagged and was killed.
     */
    public boolean handleCombatLogout(Player player) {
        Optional<UUID> attackerId = lastAttacker(player.getUniqueId());
        if (attackerId.isEmpty()) {
            return false;
        }

        Player killer = Bukkit.getPlayer(attackerId.get());
        boolean applySteal = killer == null || canSteal(killer, player);

        dropInventory(player);
        Bukkit.broadcast(messages.prefixed("combat.combat-logout", Map.of(
                "player", player.getName())));

        timeManager.handlePvpDeath(player, killer, applySteal, DeathCause.COMBAT_LOG);
        if (killer != null) {
            recordPvpKill(killer, player);
            clear(killer.getUniqueId());
        }
        clear(player.getUniqueId());
        return true;
    }

    private void dropInventory(Player player) {
        Location location = player.getLocation().clone();
        World world = location.getWorld();
        if (world != null) {
            for (ItemStack stack : player.getInventory().getContents()) {
                if (stack != null && !stack.getType().isAir()) {
                    world.dropItemNaturally(location, stack.clone());
                }
            }
        }
        player.getInventory().clear();
    }

    private record CombatTag(UUID attacker, long expiresAt) {
    }
}
