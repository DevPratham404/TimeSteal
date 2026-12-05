package com.timesteal.smp.listeners;

import com.timesteal.smp.beacon.BeaconManager;
import com.timesteal.smp.beacon.ReviveGui;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.items.ItemFactory;
import com.timesteal.smp.storage.model.BannedPlayer;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/**
 * Routes beacon interactions and cancels rituals on damage/death/quit.
 */
public final class BeaconListener implements Listener {

    private final BeaconManager beaconManager;
    private final ItemFactory itemFactory;
    private final Messages messages;

    public BeaconListener(BeaconManager beaconManager, ItemFactory itemFactory, Messages messages) {
        this.beaconManager = beaconManager;
        this.itemFactory = itemFactory;
        this.messages = messages;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onBeaconInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.BEACON) {
            return;
        }
        ItemStack item = event.getItem();
        if (!itemFactory.isType(item, com.timesteal.smp.items.CustomItemType.TIMESTONE)) {
            return;
        }

        event.setCancelled(true);
        event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);

        Player player = event.getPlayer();
        if (!player.hasPermission("timesteal.beacon.use")) {
            messages.send(player, "general.no-permission", Map.of());
            return;
        }

        int count = itemFactory.countTimestones(player);
        if (player.isSneaking()) {
            if (count >= 3) {
                beaconManager.openReviveGui(player);
            } else {
                messages.send(player, "beacon.need-three", Map.of());
            }
            return;
        }

        if (count >= 1) {
            beaconManager.startSelfRitual(player);
        } else {
            messages.send(player, "beacon.need-timestone", Map.of());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onReviveGuiClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof ReviveGui gui)) {
            return;
        }
        event.setCancelled(true);
        if (event.getRawSlot() < 0 || event.getRawSlot() >= top.getSize()) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getRawSlot() == ReviveGui.CLOSE_SLOT) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            player.closeInventory();
            return;
        }
        BannedPlayer target = gui.targetAt(event.getRawSlot());
        if (target == null) {
            return;
        }
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.3f);
        player.closeInventory();
        beaconManager.startReviveRitual(player, target);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRitualDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            beaconManager.cancelForDamage(player);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRitualDeath(PlayerDeathEvent event) {
        beaconManager.cancelForDeath(event.getEntity());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRitualQuit(PlayerQuitEvent event) {
        beaconManager.cancelForQuit(event.getPlayer());
    }
}
