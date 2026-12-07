package com.timesteal.smp.quest.personal;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.quest.QuestManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Brew five splash potions. Brewing stands have no owner, so the last player to
 * open the stand is credited for its next brew.
 */
public final class MasterBrewerQuest extends PersonalQuest {

    private final Map<Location, UUID> standUsers = new HashMap<>();

    public MasterBrewerQuest(TimeStealSMPPlugin plugin,
                             QuestManager manager,
                             UUID owner,
                             long startedAt,
                             long expiresAt) {
        super(plugin, manager, "master_brewer", owner, 5, startedAt, expiresAt);
    }

    @Override
    public Component displayName() {
        return plugin.messages().parse("<light_purple><bold>Master Brewer</bold></light_purple>", Map.of());
    }

    @Override
    public Component description() {
        return plugin.messages().parse(
                "<gray>Brew <white>5 splash potions</white>.", Map.of());
    }

    @Override
    public String plainName() {
        return "Master Brewer";
    }

    @Override
    public String plainDescription() {
        return "Brew 5 splash potions.";
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null
                || event.getClickedBlock().getType() != Material.BREWING_STAND) {
            return;
        }
        standUsers.put(event.getClickedBlock().getLocation(), event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onBrew(BrewEvent event) {
        UUID user = standUsers.get(event.getBlock().getLocation());
        if (user == null || !user.equals(owner())) {
            return;
        }
        int splash = 0;
        for (ItemStack result : event.getResults()) {
            if (result != null && result.getType() == Material.SPLASH_POTION) {
                splash += result.getAmount();
            }
        }
        if (splash > 0) {
            addProgress(splash);
        }
    }

    @Override
    protected void onDeactivate() {
        standUsers.clear();
    }
}
