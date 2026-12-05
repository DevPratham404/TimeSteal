package com.timesteal.smp.quest.global;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.Quest;
import com.timesteal.smp.quest.QuestManager;
import com.timesteal.smp.quest.QuestTier;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDeathEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Kill 50 hostile mobs first.
 */
public final class MobMassacreQuest extends Quest {

    private final Map<UUID, Integer> kills = new HashMap<>();

    public MobMassacreQuest(TimeStealSMPPlugin plugin,
                            QuestManager manager,
                            long startedAt,
                            long expiresAt) {
        super(plugin, manager, "mob_massacre", QuestTier.GLOBAL, null, 50, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<red><bold>Mob Massacre</bold></red>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Kill <white>50 hostile mobs</white> first.", Map.of());
    }

    @Override
    public String plainName() {
        return "Mob Massacre";
    }

    @Override
    public String plainDescription() {
        return "Kill 50 hostile mobs.";
    }

    @EventHandler
    public void onMobDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Enemy)) {
            return;
        }
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        int total = kills.merge(killer.getUniqueId(), 1, Integer::sum);
        int best = 0;
        for (int value : kills.values()) {
            best = Math.max(best, value);
        }
        updateProgress(best);
        if (total >= target) {
            finish(killer);
        }
    }

    @Override
    protected void onDeactivate() {
        kills.clear();
    }
}
