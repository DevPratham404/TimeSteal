package com.timesteal.smp.quest.personal;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.QuestManager;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDeathEvent;

import java.util.Map;
import java.util.UUID;

/**
 * Kill 25 Endermen.
 */
public final class EndermanHunterQuest extends PersonalQuest {

    public EndermanHunterQuest(TimeStealSMPPlugin plugin,
                               QuestManager manager,
                               UUID owner,
                               long startedAt,
                               long expiresAt) {
        super(plugin, manager, "enderman_hunter", owner, 25, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<dark_purple><bold>Enderman Hunter</bold></dark_purple>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Kill <white>25 Endermen</white>.", Map.of());
    }

    @Override
    public String plainName() {
        return "Enderman Hunter";
    }

    @Override
    public String plainDescription() {
        return "Kill 25 Endermen.";
    }

    @EventHandler
    public void onEndermanDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Enderman)) {
            return;
        }
        Player killer = event.getEntity().getKiller();
        if (!owns(killer)) {
            return;
        }
        addProgress(1);
    }
}
