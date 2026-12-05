package com.timesteal.smp.listeners;

import com.timesteal.smp.config.Messages;
import com.timesteal.smp.items.ItemFactory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/**
 * Prevents anvil/grindstone/smithing exploit paths for PDC items (rename laundering,
 * enchant transfer, netherite upgrades). PDC must never be re-derived from lore.
 */
public final class InventoryGuardListener implements Listener {

    private final ItemFactory itemFactory;
    private final Messages messages;

    public InventoryGuardListener(ItemFactory itemFactory, Messages messages) {
        this.itemFactory = itemFactory;
        this.messages = messages;
    }

    /**
     * Custom PDC items may only be used by the plugin's own recipes (for example
     * 3 Timestone Shards → Timestone). All vanilla recipes are blocked when any
     * custom item is in the crafting matrix, which prevents a Timestone (Nether
     * Star material) from being crafted into a Beacon or used in any other recipe.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (isCustom(result)) {
            // Plugin recipe result (Timestone / Chrono-Vial) — allow it.
            return;
        }
        if (containsCustom(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAnvil(PrepareAnvilEvent event) {
        if (containsCustom(event.getInventory().getContents())) {
            event.setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onGrindstone(PrepareGrindstoneEvent event) {
        if (containsCustom(event.getInventory().getContents())) {
            event.setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSmithing(PrepareSmithingEvent event) {
        if (containsCustom(event.getInventory().getContents())) {
            event.setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        InventoryType type = event.getView().getTopInventory().getType();
        if (type != InventoryType.ANVIL
                && type != InventoryType.GRINDSTONE
                && type != InventoryType.SMITHING) {
            return;
        }
        if (event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return;
        }
        if (!isCustom(event.getCurrentItem()) && !isCustom(event.getCursor())) {
            return;
        }

        event.setCancelled(true);
        if (event.getWhoClicked() instanceof Player player) {
            messages.send(player, "items.guard.blocked", Map.of());
        }
    }

    private boolean containsCustom(ItemStack[] contents) {
        if (contents == null) {
            return false;
        }
        for (ItemStack stack : contents) {
            if (isCustom(stack)) {
                return true;
            }
        }
        return false;
    }

    private boolean isCustom(ItemStack stack) {
        return itemFactory.typeOf(stack).isPresent();
    }
}
