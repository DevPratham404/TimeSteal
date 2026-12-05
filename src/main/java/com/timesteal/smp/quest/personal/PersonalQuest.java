package com.timesteal.smp.quest.personal;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.Quest;
import com.timesteal.smp.quest.QuestManager;
import com.timesteal.smp.quest.QuestTier;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Base for the six 4-hour personal contracts. Every contract is owned by a
 * single player and only that player's actions advance it.
 */
public abstract class PersonalQuest extends Quest {

    protected PersonalQuest(TimeStealSMPPlugin plugin,
                            QuestManager manager,
                            String id,
                            UUID owner,
                            int target,
                            long startedAt,
                            long expiresAt) {
        super(plugin, manager, id, QuestTier.PERSONAL, owner, target, startedAt, expiresAt);
    }

    protected boolean owns(Player player) {
        return player != null
                && owner() != null
                && player.getUniqueId().equals(owner());
    }
}
