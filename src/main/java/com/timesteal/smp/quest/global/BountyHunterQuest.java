package com.timesteal.smp.quest.global;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.Quest;
import com.timesteal.smp.quest.QuestManager;
import com.timesteal.smp.quest.QuestTier;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Survive 5 continuous minutes online with Glowing. Death/logout resets the streak.
 */
public final class BountyHunterQuest extends Quest {

    private final Map<UUID, Long> streakStart = new HashMap<>();

    public BountyHunterQuest(TimeStealSMPPlugin plugin,
                             QuestManager manager,
                             long startedAt,
                             long expiresAt) {
        super(plugin, manager, "bounty_hunter", QuestTier.GLOBAL, null, 300, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<gold><bold>Bounty Hunter</bold></gold>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Survive <white>5 minutes</white> with permanent Glowing. "
                        + "Death or logout resets your streak.", Map.of());
    }

    @Override
    public String plainName() {
        return "Bounty Hunter";
    }

    @Override
    public String plainDescription() {
        return "Survive 5 minutes with Glowing (death/logout resets).";
    }

    @Override
    protected void onActivate() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            streakStart.put(player.getUniqueId(), now);
            applyGlow(player);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        streakStart.put(event.getPlayer().getUniqueId(), System.currentTimeMillis());
        applyGlow(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        streakStart.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        streakStart.remove(event.getEntity().getUniqueId());
        event.getEntity().removePotionEffect(PotionEffectType.GLOWING);
    }

    @Override
    public void tick(long now) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.isDead()) {
                continue;
            }
            long start = streakStart.computeIfAbsent(player.getUniqueId(), ignored -> now);
            applyGlow(player);
            long elapsedSeconds = (now - start) / 1000L;
            if (elapsedSeconds >= target) {
                updateProgress(target);
                finish(player);
                return;
            }
            updateProgress((int) Math.min(Integer.MAX_VALUE, elapsedSeconds));
        }
    }

    private void applyGlow(Player player) {
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.GLOWING, 60, 0, true, false, false));
    }

    @Override
    protected void onDeactivate() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.removePotionEffect(PotionEffectType.GLOWING);
        }
        streakStart.clear();
    }
}
