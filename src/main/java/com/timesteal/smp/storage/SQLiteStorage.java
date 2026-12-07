package com.timesteal.smp.storage;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.zaxxer.hikari.HikariConfig;

import java.io.File;

/**
 * SQLite backend. A single pooled connection serialises writes and avoids
 * SQLITE_BUSY under the async tick/save workload.
 */
public final class SQLiteStorage extends AbstractSqlStorage {

    private final File databaseFile;

    public SQLiteStorage(TimeStealSMPPlugin plugin, ConfigManager config) {
        super(plugin, config);
        this.databaseFile = new File(plugin.getDataFolder(), "timesteal.db");
    }

    @Override
    protected HikariConfig hikariConfig() {
        File parent = databaseFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            plugin.getLogger().warning("Could not create plugin data directory: " + parent);
        }

        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl("jdbc:sqlite:" + databaseFile.getAbsolutePath());
        hikari.setDriverClassName("org.sqlite.JDBC");
        hikari.setMaximumPoolSize(1);
        hikari.setMinimumIdle(1);
        hikari.setMaxLifetime(0L);
        hikari.setConnectionTestQuery("SELECT 1");
        hikari.addDataSourceProperty("journal_mode", "WAL");
        hikari.addDataSourceProperty("synchronous", "NORMAL");
        hikari.addDataSourceProperty("busy_timeout", "5000");
        return hikari;
    }

    @Override
    protected String playerUpsertSql() {
        return """
                INSERT INTO players (uuid, username, time_seconds, is_banned, ban_reason,
                                     last_seen, created_at, total_stolen, deaths)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET
                    username     = excluded.username,
                    time_seconds = excluded.time_seconds,
                    is_banned    = excluded.is_banned,
                    ban_reason   = excluded.ban_reason,
                    last_seen    = excluded.last_seen,
                    total_stolen = excluded.total_stolen,
                    deaths       = excluded.deaths
                """;
    }
}
