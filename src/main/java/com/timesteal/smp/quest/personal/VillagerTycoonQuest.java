package com.timesteal.smp.quest.personal;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.QuestManager;
import io.papermc.paper.event.player.PlayerTradeEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Trade with five unique villagers. The villager UUID set is persisted so a
 * a player cannot farm the same villager across sessions.
 */
public final class VillagerTycoonQuest extends PersonalQuest {

    private final Set<UUID> villagers = new HashSet<>();

    public VillagerTycoonQuest(TimeStealSMPPlugin plugin,
                               QuestManager manager,
                               UUID owner,
                               long startedAt,
                               long expiresAt) {
        super(plugin, manager, "villager_tycoon", owner, 5, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<green><bold>Villager Tycoon</bold></green>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Trade with <white>5 unique villagers</white>.", Map.of());
    }

    @Override
    public String plainName() {
        return "Villager Tycoon";
    }

    @Override
    public String plainDescription() {
        return "Trade with 5 unique villagers.";
    }

    @EventHandler
    public void onTrade(PlayerTradeEvent event) {
        Player player = event.getPlayer();
        if (!owns(player)) {
            return;
        }
        if (!villagers.add(event.getVillager().getUniqueId())) {
            return;
        }
        updateProgress(villagers.size());
        if (completed()) {
            finish(player);
        }
    }

    @Override
    public String serializeState() {
        StringBuilder builder = new StringBuilder();
        for (UUID uuid : villagers) {
            if (builder.length() > 0) {
                builder.append(',');
            }
            builder.append(uuid);
        }
        return builder.toString();
    }

    @Override
    public void deserializeState(String state) {
        if (state == null || state.isBlank()) {
            return;
        }
        for (String token : state.split(",")) {
            try {
                villagers.add(UUID.fromString(token.trim()));
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed persisted entries.
            }
        }
    }
}
