package com.timesteal.smp.items;

import com.timesteal.smp.TimeStealSMPPlugin;
import org.bukkit.NamespacedKey;

/**
 * Every PersistentDataContainer key and recipe key used by the plugin.
 * Namespace is derived from the plugin name (timestealsmp).
 */
public final class ItemKeys {

    private final NamespacedKey itemType;
    private final NamespacedKey storedSeconds;
    private final NamespacedKey itemUid;
    private final NamespacedKey timestone;
    private final NamespacedKey timestoneShard;
    private final NamespacedKey crafted;

    private final NamespacedKey recipeTimestoneTop;
    private final NamespacedKey recipeTimestoneMiddle;
    private final NamespacedKey recipeTimestoneBottom;
    private final NamespacedKey recipeChronoVial;

    public ItemKeys(TimeStealSMPPlugin plugin) {
        this.itemType = new NamespacedKey(plugin, "item_type");
        this.storedSeconds = new NamespacedKey(plugin, "stored_seconds");
        this.itemUid = new NamespacedKey(plugin, "item_uid");
        this.timestone = new NamespacedKey(plugin, "timestone");
        this.timestoneShard = new NamespacedKey(plugin, "timestone_shard");
        this.crafted = new NamespacedKey(plugin, "crafted");

        this.recipeTimestoneTop = new NamespacedKey(plugin, "timestone_top");
        this.recipeTimestoneMiddle = new NamespacedKey(plugin, "timestone_middle");
        this.recipeTimestoneBottom = new NamespacedKey(plugin, "timestone_bottom");
        this.recipeChronoVial = new NamespacedKey(plugin, "chrono_vial");
    }

    public NamespacedKey itemType() {
        return itemType;
    }

    public NamespacedKey storedSeconds() {
        return storedSeconds;
    }

    public NamespacedKey itemUid() {
        return itemUid;
    }

    public NamespacedKey timestone() {
        return timestone;
    }

    public NamespacedKey timestoneShard() {
        return timestoneShard;
    }

    public NamespacedKey crafted() {
        return crafted;
    }

    public NamespacedKey recipeTimestoneTop() {
        return recipeTimestoneTop;
    }

    public NamespacedKey recipeTimestoneMiddle() {
        return recipeTimestoneMiddle;
    }

    public NamespacedKey recipeTimestoneBottom() {
        return recipeTimestoneBottom;
    }

    public NamespacedKey recipeChronoVial() {
        return recipeChronoVial;
    }
}
