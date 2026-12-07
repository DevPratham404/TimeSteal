package com.timesteal.smp.quest.global;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.Quest;
import com.timesteal.smp.quest.QuestManager;
import com.timesteal.smp.quest.QuestTier;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.Map;

/**
 * First player to reach Y >= 120 in the Nether wins.
 */
public final class NetherSprinterQuest extends Quest {

    public NetherSprinterQuest(TimeStealSMPPlugin plugin,
                               QuestManager manager,
                               long startedAt,
                               long expiresAt) {
        super(plugin, manager, "nether_sprinter", QuestTier.GLOBAL, null, 1, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<light_purple><bold>Nether Sprinter</bold></light_purple>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Reach <white>Y=120</white> in the Nether first.", Map.of());
    }

    @Override
    public String plainName() {
        return "Nether Sprinter";
    }

    @Override
    public String plainDescription() {
        return "Reach Y=120 in the Nether.";
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo().getWorld() == null
                || event.getTo().getWorld().getEnvironment() != World.Environment.NETHER) {
            return;
        }
        if (event.getTo().getY() < 120.0) {
            return;
        }
        Player player = event.getPlayer();
        updateProgress(target);
        finish(player);
    }
}
