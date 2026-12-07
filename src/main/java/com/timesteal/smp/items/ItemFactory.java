package com.timesteal.smp.items;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.time.TimeFormatter;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Builds PDC-tagged items and owns their crafting recipes.
 *
 * Identity rules:
 *  - item_type is always authoritative
 *  - explicit timestone / timestone_shard byte tags satisfy the spec
 *  - Material must match the enum
 *  - shards intentionally have no per-item UID so ExactChoice can match all shards
 */
public final class ItemFactory {

    private final TimeStealSMPPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final ItemKeys keys;

    public ItemFactory(TimeStealSMPPlugin plugin,
                       ConfigManager config,
                       Messages messages,
                       ItemKeys keys) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.keys = keys;
    }

    public ItemKeys keys() {
        return keys;
    }

    // ── construction ────────────────────────────────────────────────────────

    public ItemStack createTimeBottle(long seconds) {
        long safe = Math.max(1L, seconds);
        Map<String, String> placeholders = Map.of("time", TimeFormatter.formatHoursMinutes(safe));
        ItemStack item = build(
                CustomItemType.TIME_BOTTLE,
                messages.component("items.time-bottle.name", placeholders),
                lore("items.time-bottle.lore", placeholders),
                config.timeBottleGlow(),
                true,
                meta -> meta.getPersistentDataContainer().set(
                        keys.storedSeconds(), PersistentDataType.LONG, safe));
        return item;
    }

    public ItemStack createChronoVial() {
        Map<String, String> placeholders = Map.of(
                "time", TimeFormatter.formatHoursMinutes(config.chronoTransferSeconds()));
        return build(
                CustomItemType.CHRONO_VIAL,
                messages.component("items.chrono-vial.name", placeholders),
                lore("items.chrono-vial.lore", placeholders),
                config.chronoVialGlow(),
                true,
                null);
    }

    public ItemStack createTimestone() {
        Map<String, String> placeholders = Map.of(
                "time", TimeFormatter.formatHoursMinutes(config.beaconSelfBoostSeconds()));
        return build(
                CustomItemType.TIMESTONE,
                messages.component("items.timestone.name", placeholders),
                lore("items.timestone.lore", placeholders),
                config.timestoneGlow(),
                true,
                meta -> meta.getPersistentDataContainer().set(
                        keys.timestone(), PersistentDataType.BYTE, (byte) 1));
    }

    public ItemStack createTimestoneShard() {
        return build(
                CustomItemType.TIMESTONE_SHARD,
                messages.component("items.timestone-shard.name"),
                lore("items.timestone-shard.lore", Map.of()),
                config.timestoneShardGlow(),
                false,
                meta -> meta.getPersistentDataContainer().set(
                        keys.timestoneShard(), PersistentDataType.BYTE, (byte) 1));
    }

    private ItemStack build(CustomItemType type,
                            Component name,
                            List<Component> lore,
                            boolean glow,
                            boolean uniqueUid,
                            Consumer<ItemMeta> extra) {
        ItemStack item = new ItemStack(type.material());
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name);
        if (!lore.isEmpty()) {
            meta.lore(lore);
        }
        meta.setEnchantmentGlintOverride(glow);

        PersistentDataContainer container = meta.getPersistentDataContainer();
        container.set(keys.itemType(), PersistentDataType.STRING, type.id());
        container.set(keys.crafted(), PersistentDataType.BYTE, (byte) 1);
        if (uniqueUid) {
            container.set(keys.itemUid(), PersistentDataType.STRING, UUID.randomUUID().toString());
        }
        if (extra != null) {
            extra.accept(meta);
        }
        item.setItemMeta(meta);
        return item;
    }

    private List<Component> lore(String key, Map<String, String> placeholders) {
        List<Component> lines = new ArrayList<>();
        for (String line : messages.rawList(key)) {
            lines.add(messages.parse(line, placeholders));
        }
        return lines;
    }

    // ── validation ──────────────────────────────────────────────────────────

    public Optional<CustomItemType> typeOf(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return Optional.empty();
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return Optional.empty();
        }
        PersistentDataContainer container = meta.getPersistentDataContainer();
        String id = container.get(keys.itemType(), PersistentDataType.STRING);

        CustomItemType type = null;
        if (id != null) {
            type = CustomItemType.byId(id).orElse(null);
        } else if (container.has(keys.timestone(), PersistentDataType.BYTE)) {
            type = CustomItemType.TIMESTONE;
        } else if (container.has(keys.timestoneShard(), PersistentDataType.BYTE)) {
            type = CustomItemType.TIMESTONE_SHARD;
        }

        if (type == null || !type.matches(stack.getType())) {
            return Optional.empty();
        }
        return Optional.of(type);
    }

    public boolean isType(ItemStack stack, CustomItemType type) {
        return typeOf(stack).filter(found -> found == type).isPresent();
    }

    public long storedSeconds(ItemStack stack) {
        if (!isType(stack, CustomItemType.TIME_BOTTLE)) {
            return 0L;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return 0L;
        }
        Long stored = meta.getPersistentDataContainer()
                .get(keys.storedSeconds(), PersistentDataType.LONG);
        return stored == null ? 0L : Math.max(0L, stored);
    }

    public int countTimestones(Player player) {
        int count = 0;
        ItemStack main = player.getInventory().getItemInMainHand();
        if (isType(main, CustomItemType.TIMESTONE)) {
            count += main.getAmount();
        }
        ItemStack off = player.getInventory().getItemInOffHand();
        if (isType(off, CustomItemType.TIMESTONE)) {
            count += off.getAmount();
        }
        return count;
    }

    /**
     * Consumes up to {@code amount} timestones from main hand then off hand.
     *
     * @return how many were actually consumed
     */
    public int consumeTimestones(Player player, int amount) {
        int remaining = Math.max(0, amount);
        int consumed = 0;

        ItemStack main = player.getInventory().getItemInMainHand();
        if (isType(main, CustomItemType.TIMESTONE)) {
            int take = Math.min(main.getAmount(), remaining);
            main.setAmount(main.getAmount() - take);
            if (main.getAmount() <= 0) {
                player.getInventory().setItemInMainHand(null);
            }
            remaining -= take;
            consumed += take;
        }

        if (remaining > 0) {
            ItemStack off = player.getInventory().getItemInOffHand();
            if (isType(off, CustomItemType.TIMESTONE)) {
                int take = Math.min(off.getAmount(), remaining);
                off.setAmount(off.getAmount() - take);
                if (off.getAmount() <= 0) {
                    player.getInventory().setItemInOffHand(null);
                }
                consumed += take;
            }
        }
        return consumed;
    }

    public void giveOrDrop(Player player, ItemStack item) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
        if (!leftovers.isEmpty()) {
            for (ItemStack leftover : leftovers.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
            player.sendMessage(messages.prefixed("time.inventory-full", Map.of()));
        }
    }

    // ── recipes ─────────────────────────────────────────────────────────────

    public void registerRecipes() {
        unregisterRecipes();

        ItemStack shard = createTimestoneShard();
        ItemStack timestone = createTimestone();
        RecipeChoice shardChoice = new RecipeChoice.ExactChoice(shard);

        registerTimestoneRecipe(keys.recipeTimestoneTop(), timestone, shardChoice,
                new String[]{"SSS", "   ", "   "});
        registerTimestoneRecipe(keys.recipeTimestoneMiddle(), timestone, shardChoice,
                new String[]{"   ", "SSS", "   "});
        registerTimestoneRecipe(keys.recipeTimestoneBottom(), timestone, shardChoice,
                new String[]{"   ", "   ", "SSS"});

        ShapedRecipe vial = new ShapedRecipe(keys.recipeChronoVial(), createChronoVial());
        vial.shape("GAG", "GDG", " G ");
        vial.setIngredient('G', Material.GLASS_BOTTLE);
        vial.setIngredient('A', Material.AMETHYST_SHARD);
        vial.setIngredient('D', Material.DIAMOND);
        Bukkit.addRecipe(vial);

        plugin.getLogger().info("Registered time item recipes.");
    }

    private void registerTimestoneRecipe(org.bukkit.NamespacedKey key,
                                         ItemStack result,
                                         RecipeChoice shardChoice,
                                         String[] shape) {
        ShapedRecipe recipe = new ShapedRecipe(key, result);
        recipe.shape(shape);
        recipe.setIngredient('S', shardChoice);
        Bukkit.addRecipe(recipe);
    }

    public void unregisterRecipes() {
        Bukkit.removeRecipe(keys.recipeTimestoneTop());
        Bukkit.removeRecipe(keys.recipeTimestoneMiddle());
        Bukkit.removeRecipe(keys.recipeTimestoneBottom());
        Bukkit.removeRecipe(keys.recipeChronoVial());
    }
}
