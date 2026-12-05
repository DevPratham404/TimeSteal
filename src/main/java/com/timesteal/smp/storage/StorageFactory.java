package com.timesteal.smp.storage;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;

/**
 * Chooses the storage backend from config.yml.
 */
public final class StorageFactory {

    private StorageFactory() {
    }

    public static Storage create(TimeStealSMPPlugin plugin, ConfigManager config) {
        if ("mysql".equalsIgnoreCase(config.storageType())) {
            plugin.getLogger().info("Using MySQL storage.");
            return new MySQLStorage(plugin, config);
        }
        plugin.getLogger().info("Using SQLite storage.");
        return new SQLiteStorage(plugin, config);
    }
}
