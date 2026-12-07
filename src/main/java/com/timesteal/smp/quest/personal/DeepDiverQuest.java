package com.timesteal.smp.quest.personal;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.QuestManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockBreakEvent;

import java.util.Map;
import java.util.UUID;

/**
 * Mine 12 diamond ore blocks (stone or deepslate variants).
 */
public final class DeepDiverQuest extends PersonalQuest {

    public DeepDiverQuest(TimeStealSMPPlugin plugin,
                          QuestManager manager,
                          UUID owner,
                          long startedAt,
                          long expiresAt) {
        super(plugin, manager, "deep_diver", owner, 12, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<blue><bold>Deep Diver</bold></blue>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Mine <white>12 diamond ore</white>.", Map.of());
    }

    @Override
    public String plainName() {
        return "Deep Diver";
    }

    @Override
    public String plainDescription() {
        return "Mine 12 diamond ore.";
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Material type = event.getBlock().getType();
        if (type != Material.DIAMOND_ORE && type != Material.DEEPSLATE_DIAMOND_ORE) {
            return;
        }
        Player player = event.getPlayer();
        if (!owns(player)) {
            return;
        }
        addProgress(1);
    }
}
