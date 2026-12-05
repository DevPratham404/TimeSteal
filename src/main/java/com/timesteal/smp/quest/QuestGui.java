package com.timesteal.smp.quest;

import com.timesteal.smp.config.Messages;
import com.timesteal.smp.time.TimeFormatter;
import com.timesteal.smp.time.TimeManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Dual-tier quest GUI: global race + personal contract, with progress bars.
 */
public final class QuestGui implements InventoryHolder {

    public static final int GLOBAL_SLOT = 4;
    public static final int PERSONAL_SLOT = 22;
    public static final int TIME_SLOT = 40;
    public static final int CLOSE_SLOT = 45;
    public static final int REFRESH_SLOT = 49;

    private final Messages messages;
    private final QuestManager manager;
    private final TimeManager timeManager;
    private final Inventory inventory;

    public QuestGui(Messages messages,
                    QuestManager manager,
                    TimeManager timeManager,
                    Player viewer) {
        this.messages = messages;
        this.manager = manager;
        this.timeManager = timeManager;
        this.inventory = Bukkit.createInventory(this, 54, messages.component("gui.quest-title"));

        ItemStack filler = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        fillerMeta.displayName(Component.text(" "));
        filler.setItemMeta(fillerMeta);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }

        long now = System.currentTimeMillis();
        inventory.setItem(GLOBAL_SLOT, globalItem(manager.activeGlobal(), now));
        inventory.setItem(PERSONAL_SLOT, personalItem(manager.personalQuest(viewer.getUniqueId()), now));
        inventory.setItem(TIME_SLOT, timeItem(viewer));
        inventory.setItem(CLOSE_SLOT, closeItem());
        inventory.setItem(REFRESH_SLOT, refreshItem());
    }

    private ItemStack timeItem(Player viewer) {
        ItemStack item = new ItemStack(Material.CLOCK);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(messages.component("gui.your-time"));
        long seconds = Math.max(0L, timeManager.timeSeconds(viewer.getUniqueId()));
        meta.lore(List.of(
                messages.parse("<gray>Remaining: <white>{time}</white>",
                        Map.of("time", TimeFormatter.format(seconds))),
                messages.parse("<dark_gray>{short}",
                        Map.of("short", TimeFormatter.formatShort(seconds)))));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack globalItem(Quest quest, long now) {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(messages.component("gui.global-item"));
        List<Component> lore = new ArrayList<>();
        if (quest == null) {
            lore.add(messages.component("gui.inactive"));
        } else {
            lore.add(quest.displayName());
            lore.add(Component.empty());
            lore.add(quest.description());
            lore.add(Component.empty());
            lore.add(progressLine(quest));
            lore.add(timeLeft(quest, now));
            lore.add(Component.empty());
            lore.add(messages.component("gui.reward-global"));
            lore.add(messages.component("gui.first-wins"));
        }
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(quest != null);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack personalItem(Quest quest, long now) {
        ItemStack item = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(messages.component("gui.personal-item"));
        List<Component> lore = new ArrayList<>();
        if (quest == null) {
            lore.add(messages.component("gui.inactive"));
        } else {
            lore.add(quest.displayName());
            lore.add(Component.empty());
            lore.add(quest.description());
            lore.add(Component.empty());
            lore.add(progressLine(quest));
            lore.add(timeLeft(quest, now));
            lore.add(Component.empty());
            lore.add(messages.component("gui.reward-personal"));
        }
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(quest != null);
        item.setItemMeta(meta);
        return item;
    }

    private Component progressLine(Quest quest) {
        return messages.parse(
                "<gray>Progress: <white>{progress}/{target}</white> <dark_gray>{bar}</dark_gray> <white>{percent}%",
                Map.of(
                        "progress", String.valueOf(quest.progress()),
                        "target", String.valueOf(quest.target()),
                        "bar", quest.progressBar(),
                        "percent", String.valueOf(quest.percent())));
    }

    private Component timeLeft(Quest quest, long now) {
        long remaining = quest.remainingSeconds(now);
        if (remaining <= 0L) {
            return messages.parse("<gray>Time left: <white>—", Map.of());
        }
        return messages.component("gui.time-left", Map.of(
                "time", TimeFormatter.format(remaining)));
    }

    private ItemStack refreshItem() {
        ItemStack item = new ItemStack(Material.LIME_DYE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(messages.component("gui.refresh"));
        meta.lore(List.of(messages.component("gui.refresh-lore")));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack closeItem() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(messages.component("gui.close"));
        meta.lore(List.of(messages.component("gui.close-lore")));
        item.setItemMeta(meta);
        return item;
    }

    public void open(Player player) {
        player.openInventory(inventory);
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.7f, 1.2f);
    }

    public void refresh(Player player) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
        player.closeInventory();
        new QuestGui(messages, manager, timeManager, player).open(player);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
