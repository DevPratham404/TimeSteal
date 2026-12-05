package com.timesteal.smp.quest.global;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.Quest;
import com.timesteal.smp.quest.QuestManager;
import com.timesteal.smp.quest.QuestTier;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockBreakEvent;

import java.util.Map;

/**
 * First player to mine Ancient Debris wins.
 */
public final class TreasureSeekerQuest extends Quest {

    public TreasureSeekerQuest(TimeStealSMPPlugin plugin,
                               QuestManager manager,
                               long startedAt,
                               long expiresAt) {
        super(plugin, manager, "treasure_seeker", QuestTier.GLOBAL, null, 1, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<gold><bold>Treasure Seeker</bold></gold>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Be the first to mine <white>Ancient Debris</white>.", Map.of());
    }

    @Override
    public String plainName() {
        return "Treasure Seeker";
    }

    @Override
    public String plainDescription() {
        return "Be the first to mine Ancient Debris.";
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (event.getBlock().getType() != Material.ANCIENT_DEBRIS) {
            return;
        }
        updateProgress(target);
        finish(event.getPlayer());
    }
}
