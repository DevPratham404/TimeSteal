package com.timesteal.smp.listeners;

import com.timesteal.smp.config.Messages;
import com.timesteal.smp.items.CustomItemType;
import com.timesteal.smp.items.ItemFactory;
import com.timesteal.smp.items.ItemManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Optional;

/**
 * Right-click behaviour for Time Bottles, Chrono-Vials, Timestones, and Shards.
 * Only PDC-validated items are considered.
 */
public final class ItemListener implements Listener {

    private static final String ITEM_PERMISSION = "timesteal.items.use";

    private final ItemFactory itemFactory;
    private final ItemManager itemManager;
    private final Messages messages;

    public ItemListener(ItemFactory itemFactory, ItemManager itemManager, Messages messages) {
        this.itemFactory = itemFactory;
        this.itemManager = itemManager;
        this.messages = messages;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        Optional<CustomItemType> typeOptional = itemFactory.typeOf(item);
        if (typeOptional.isEmpty()) {
            return;
        }

        CustomItemType type = typeOptional.get();
        switch (type) {
            case TIME_BOTTLE -> {
                if (!checkPermission(player)) {
                    event.setCancelled(true);
                    return;
                }
                event.setCancelled(true);
                event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
                itemManager.useTimeBottle(player, item, handOf(event));
            }
            case CHRONO_VIAL -> {
                event.setCancelled(true);
                event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
                if (!checkPermission(player)) {
                    return;
                }
                messages.send(player, "time.vial-need-player", Map.of());
            }
            case TIMESTONE -> {
                // Let BeaconListener handle actual beacon interactions.
                if (action == Action.RIGHT_CLICK_BLOCK
                        && event.getClickedBlock() != null
                        && event.getClickedBlock().getType() == Material.BEACON) {
                    return;
                }
                event.setCancelled(true);
                messages.send(player, "beacon.revive-click-hint", Map.of());
            }
            case TIMESTONE_SHARD -> event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Player target)) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItem(event.getHand());
        if (!itemFactory.isType(item, CustomItemType.CHRONO_VIAL)) {
            return;
        }
        event.setCancelled(true);
        if (!checkPermission(player)) {
            return;
        }
        itemManager.useChronoVial(player, target, item, event.getHand());
    }

    private boolean checkPermission(Player player) {
        if (player.hasPermission(ITEM_PERMISSION)) {
            return true;
        }
        messages.send(player, "general.no-permission", Map.of());
        return false;
    }

    private EquipmentSlot handOf(PlayerInteractEvent event) {
        return event.getHand() == null ? EquipmentSlot.HAND : event.getHand();
    }
}
