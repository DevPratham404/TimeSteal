package com.timesteal.smp.beacon;

import com.timesteal.smp.config.Messages;
import com.timesteal.smp.storage.model.BannedPlayer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Selection GUI for the Revive Ritual. All clicks are cancelled by the listener.
 */
public final class ReviveGui implements InventoryHolder {

    public static final int CLOSE_SLOT = 49;

    private static final int[] HEAD_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final Messages messages;
    private final Inventory inventory;
    private final Map<Integer, BannedPlayer> targets = new HashMap<>();

    public ReviveGui(Messages messages, List<BannedPlayer> banned) {
        this.messages = messages;
        this.inventory = Bukkit.createInventory(this, 54, messages.component("beacon.revive-title"));

        ItemStack filler = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        var fillerMeta = filler.getItemMeta();
        fillerMeta.displayName(Component.text(" "));
        filler.setItemMeta(fillerMeta);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }

        int index = 0;
        for (BannedPlayer player : banned) {
            if (index >= HEAD_SLOTS.length) {
                break;
            }
            int slot = HEAD_SLOTS[index++];
            inventory.setItem(slot, head(player));
            targets.put(slot, player);
        }
        inventory.setItem(CLOSE_SLOT, closeItem());
    }

    private ItemStack closeItem() {
        ItemStack item = new ItemStack(Material.BARRIER);
        var meta = item.getItemMeta();
        meta.displayName(messages.component("gui.close"));
        meta.lore(List.of(messages.component("gui.close-lore")));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack head(BannedPlayer banned) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        UUID uuid = banned.uuid();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));

        String name = banned.username() == null || banned.username().isBlank()
                ? uuid.toString().substring(0, 8)
                : banned.username();
        meta.displayName(messages.parse("<white><bold>{player}</bold></white>",
                Map.of("player", name)));

        String reason = banned.reason() == null || banned.reason().isBlank()
                ? "Time expired"
                : banned.reason();
        Map<String, String> placeholders = Map.of(
                "date", DATE_FORMAT.format(Instant.ofEpochMilli(banned.bannedAt())),
                "reason", reason);
        List<Component> lore = messages.rawList("beacon.revive-head-lore").stream()
                .map(line -> messages.parse(line, placeholders))
                .toList();
        meta.lore(lore);
        head.setItemMeta(meta);
        return head;
    }

    public void open(Player player) {
        player.openInventory(inventory);
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.7f, 0.9f);
    }

    public BannedPlayer targetAt(int slot) {
        return targets.get(slot);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
