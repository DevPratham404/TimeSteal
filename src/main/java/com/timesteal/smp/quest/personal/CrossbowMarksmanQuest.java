package com.timesteal.smp.quest.personal;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.QuestManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;

/**
 * Kill one player with a crossbow held in the main hand at the moment of death.
 */
public final class CrossbowMarksmanQuest extends PersonalQuest {

    public CrossbowMarksmanQuest(TimeStealSMPPlugin plugin,
                                 QuestManager manager,
                                 UUID owner,
                                 long startedAt,
                                 long expiresAt) {
        super(plugin, manager, "crossbow_marksman", owner, 1, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<aqua><bold>Crossbow Marksman</bold></aqua>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Kill a player with a <white>crossbow</white>.", Map.of());
    }

    @Override
    public String plainName() {
        return "Crossbow Marksman";
    }

    @Override
    public String plainDescription() {
        return "Kill a player with a crossbow.";
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (!owns(killer)) {
            return;
        }
        ItemStack hand = killer.getInventory().getItemInMainHand();
        if (hand.getType() != Material.CROSSBOW) {
            return;
        }
        addProgress(1);
    }
}
