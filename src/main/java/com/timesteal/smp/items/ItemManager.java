package com.timesteal.smp.items;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.storage.model.PlayerTimeData;
import com.timesteal.smp.time.TimeFormatter;
import com.timesteal.smp.time.TimeManager;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/**
 * Item economy operations. Every mutation validates PDC type and Material before
 * touching a timer; consumption happens before time is granted.
 */
public final class ItemManager {

    private final TimeStealSMPPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final TimeManager timeManager;
    private final ItemFactory itemFactory;

    public ItemManager(TimeStealSMPPlugin plugin,
                       ConfigManager config,
                       Messages messages,
                       TimeManager timeManager,
                       ItemFactory itemFactory) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.timeManager = timeManager;
        this.itemFactory = itemFactory;
    }

    public ItemFactory itemFactory() {
        return itemFactory;
    }

    // ── withdraw ────────────────────────────────────────────────────────────

    public boolean withdraw(Player player, int hours) {
        PlayerTimeData data = timeManager.data(player.getUniqueId());
        if (data == null) {
            messages.send(player, "general.player-not-found-db",
                    Map.of("player", player.getName()));
            return false;
        }

        int minimum = config.minWithdrawHours();
        if (hours < minimum) {
            messages.send(player, "time.withdraw-min",
                    Map.of("hours", String.valueOf(minimum)));
            return false;
        }

        long current = data.timeSeconds();
        long amount = hours * 3_600L;
        long reserve = config.withdrawMinRemainingSeconds();
        if (amount > current) {
            long max = current / 3_600L;
            messages.send(player, "time.withdraw-too-much",
                    Map.of("max", String.valueOf(Math.max(0L, max))));
            return false;
        }
        if (current - amount < reserve) {
            messages.send(player, "time.withdraw-reserve",
                    Map.of("time", TimeFormatter.format(reserve)));
            return false;
        }

        long removed = timeManager.removeTime(player.getUniqueId(), amount);
        if (removed <= 0L) {
            messages.send(player, "time.withdraw-too-much",
                    Map.of("max", String.valueOf(current / 3_600L)));
            return false;
        }

        ItemStack bottle = itemFactory.createTimeBottle(removed);
        itemFactory.giveOrDrop(player, bottle);
        timeManager.refreshHud(player);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
        messages.send(player, "time.withdrew",
                Map.of("time", TimeFormatter.formatHoursMinutes(removed)));
        return true;
    }

    public boolean withdrawTimestone(Player player, int count) {
        PlayerTimeData data = timeManager.data(player.getUniqueId());
        if (data == null) {
            messages.send(player, "general.player-not-found-db",
                    Map.of("player", player.getName()));
            return false;
        }
        if (count < 1 || count > 64) {
            messages.send(player, "general.invalid-number",
                    Map.of("input", String.valueOf(count)));
            return false;
        }

        long unitCost = config.timestoneWithdrawSeconds();
        long amount = unitCost * count;
        long current = data.timeSeconds();
        long reserve = config.withdrawMinRemainingSeconds();
        if (amount > current) {
            long maxStones = Math.max(0L, (current - reserve) / unitCost);
            messages.send(player, "time.withdraw-stone-too-much",
                    Map.of("max", String.valueOf(maxStones),
                           "cost", TimeFormatter.formatHoursMinutes(unitCost)));
            return false;
        }
        if (current - amount < reserve) {
            messages.send(player, "time.withdraw-reserve",
                    Map.of("time", TimeFormatter.format(reserve)));
            return false;
        }

        long removed = timeManager.removeTime(player.getUniqueId(), amount);
        if (removed <= 0L) {
            long maxStones = Math.max(0L, (current - reserve) / unitCost);
            messages.send(player, "time.withdraw-stone-too-much",
                    Map.of("max", String.valueOf(maxStones),
                           "cost", TimeFormatter.formatHoursMinutes(unitCost)));
            return false;
        }

        ItemStack stones = itemFactory.createTimestone();
        stones.setAmount(count);
        itemFactory.giveOrDrop(player, stones);
        timeManager.refreshHud(player);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
        messages.send(player, "time.withdrew-stone",
                Map.of("amount", String.valueOf(count),
                       "time", TimeFormatter.formatHoursMinutes(removed)));
        return true;
    }

    // ── Time Bottle ─────────────────────────────────────────────────────────

    public boolean useTimeBottle(Player player, ItemStack item, EquipmentSlot slot) {
        if (!itemFactory.isType(item, CustomItemType.TIME_BOTTLE)) {
            return false;
        }
        long stored = itemFactory.storedSeconds(item);
        if (stored <= 0L) {
            consumeOne(player, item, slot);
            messages.send(player, "time.bottle-invalid", Map.of());
            return false;
        }

        // Consume first, then grant — never the other way around.
        consumeOne(player, item, slot);
        timeManager.addTime(player.getUniqueId(), stored);
        timeManager.refreshHud(player);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.4f);
        messages.send(player, "time.bottle-used",
                Map.of("time", TimeFormatter.format(stored)));
        return true;
    }

    // ── Chrono-Vial ─────────────────────────────────────────────────────────

    public boolean useChronoVial(Player user, Player target, ItemStack item, EquipmentSlot slot) {
        if (!itemFactory.isType(item, CustomItemType.CHRONO_VIAL)) {
            return false;
        }
        if (target == null || user.getUniqueId().equals(target.getUniqueId())) {
            messages.send(user, "time.vial-self", Map.of());
            return false;
        }

        long transfer = config.chronoTransferSeconds();
        PlayerTimeData userData = timeManager.data(user.getUniqueId());
        PlayerTimeData targetData = timeManager.data(target.getUniqueId());
        if (userData == null || targetData == null) {
            return false;
        }
        if (userData.timeSeconds() <= transfer) {
            messages.send(user, "time.vial-insufficient",
                    Map.of("time", TimeFormatter.format(transfer)));
            return false;
        }

        userData.removeTime(transfer);
        targetData.addTime(transfer);
        targetData.resetEliminated();
        timeManager.saveAsync(userData);
        timeManager.saveAsync(targetData);
        timeManager.refreshHud(user);
        timeManager.refreshHud(target);

        consumeOne(user, item, slot);
        user.playSound(user.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.6f);
        target.playSound(target.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.6f);
        messages.send(user, "time.vial-used", Map.of(
                "time", TimeFormatter.format(transfer),
                "player", target.getName()));
        messages.send(target, "time.vial-received", Map.of(
                "time", TimeFormatter.format(transfer),
                "player", user.getName()));
        return true;
    }

    private void consumeOne(Player player, ItemStack item, EquipmentSlot slot) {
        int newAmount = item.getAmount() - 1;
        if (newAmount <= 0) {
            if (slot == EquipmentSlot.OFF_HAND) {
                player.getInventory().setItemInOffHand(null);
            } else {
                player.getInventory().setItemInMainHand(null);
            }
        } else {
            item.setAmount(newAmount);
        }
    }
}
