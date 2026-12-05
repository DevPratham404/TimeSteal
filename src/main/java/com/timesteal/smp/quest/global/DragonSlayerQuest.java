package com.timesteal.smp.quest.global;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.Quest;
import com.timesteal.smp.quest.QuestManager;
import com.timesteal.smp.quest.QuestTier;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Deal 150 cumulative damage to the Ender Dragon. First player to reach it wins.
 */
public final class DragonSlayerQuest extends Quest {

    private final Map<UUID, Double> damage = new HashMap<>();

    public DragonSlayerQuest(TimeStealSMPPlugin plugin,
                             QuestManager manager,
                             long startedAt,
                             long expiresAt) {
        super(plugin, manager, "dragon_slayer", QuestTier.GLOBAL, null, 150, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<dark_purple><bold>Dragon Slayer</bold></dark_purple>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Deal <white>150 damage</white> to the Ender Dragon. First to finish wins.",
                Map.of());
    }

    @Override
    public String plainName() {
        return "Dragon Slayer";
    }

    @Override
    public String plainDescription() {
        return "Deal 150 damage to the Ender Dragon.";
    }

    @EventHandler(ignoreCancelled = true)
    public void onDragonDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof EnderDragon)) {
            return;
        }
        Player player = resolvePlayer(event.getDamager());
        if (player == null) {
            return;
        }
        double amount = event.getFinalDamage();
        if (amount <= 0.0) {
            return;
        }
        double total = damage.merge(player.getUniqueId(), amount, Double::sum);
        int best = 0;
        for (double value : damage.values()) {
            best = Math.max(best, (int) Math.floor(value));
        }
        updateProgress(best);
        if (total >= target) {
            finish(player);
        }
    }

    private Player resolvePlayer(org.bukkit.entity.Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    @Override
    protected void onDeactivate() {
        damage.clear();
    }
}
