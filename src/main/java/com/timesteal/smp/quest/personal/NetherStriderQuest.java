package com.timesteal.smp.quest.personal;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.QuestManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.Map;
import java.util.UUID;

/**
 * Travel 2,000 horizontal blocks in the Nether. Only block-change moves count.
 */
public final class NetherStriderQuest extends PersonalQuest {

    private double carry;

    public NetherStriderQuest(TimeStealSMPPlugin plugin,
                              QuestManager manager,
                              UUID owner,
                              long startedAt,
                              long expiresAt) {
        super(plugin, manager, "nether_strider", owner, 2_000, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<red><bold>Nether Strider</bold></red>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Travel <white>2,000 blocks</white> in the Nether.", Map.of());
    }

    @Override
    public String plainName() {
        return "Nether Strider";
    }

    @Override
    public String plainDescription() {
        return "Travel 2,000 blocks in the Nether.";
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!owns(player)) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || to.getWorld() == null
                || to.getWorld().getEnvironment() != World.Environment.NETHER) {
            return;
        }
        if (from.getWorld() != to.getWorld()) {
            return;
        }
        if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        carry += Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ());
        int whole = (int) carry;
        if (whole <= 0) {
            return;
        }
        carry -= whole;
        addProgress(whole);
    }
}
