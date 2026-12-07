package com.timesteal.smp.items;

import org.bukkit.Material;

import java.util.Optional;

/**
 * The four physical time items. Identity is always PDC-based; Material is only a
 * sanity check.
 */
public enum CustomItemType {
    TIME_BOTTLE("time_bottle", Material.GLASS_BOTTLE),
    CHRONO_VIAL("chrono_vial", Material.HONEY_BOTTLE),
    TIMESTONE("timestone", Material.NETHER_STAR),
    TIMESTONE_SHARD("timestone_shard", Material.AMETHYST_SHARD);

    private final String id;
    private final Material material;

    CustomItemType(String id, Material material) {
        this.id = id;
        this.material = material;
    }

    public String id() {
        return id;
    }

    public Material material() {
        return material;
    }

    public boolean matches(Material other) {
        return material == other;
    }

    public static Optional<CustomItemType> byId(String id) {
        if (id == null) {
            return Optional.empty();
        }
        for (CustomItemType value : values()) {
            if (value.id.equalsIgnoreCase(id)) {
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }
}
