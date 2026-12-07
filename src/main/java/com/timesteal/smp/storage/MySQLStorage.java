package com.timesteal.smp.storage;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.zaxxer.hikari.HikariConfig;

/**
 * MySQL backend using a conventional Hikari pool. Credentials come from
 * config.yml and are never logged.
 */
public final class MySQLStorage extends AbstractSqlStorage {

    public MySQLStorage(TimeStealSMPPlugin plugin, ConfigManager config) {
        super(plugin, config);
    }

    @Override
    protected HikariConfig hikariConfig() {
        HikariConfig hikari = new HikariConfig();
        boolean useSsl = config.mysqlUseSsl();
        String sslParams = useSsl ? "useSSL=true" : "useSSL=false&allowPublicKeyRetrieval=true";
        String url = "jdbc:mysql://" + config.mysqlHost() + ":" + config.mysqlPort() + "/"
                + config.mysqlDatabase()
                + "?" + sslParams + "&characterEncoding=utf8&serverTimezone=UTC";
        hikari.setJdbcUrl(url);
        hikari.setDriverClassName("com.mysql.cj.jdbc.Driver");
        hikari.setUsername(config.mysqlUsername());
        hikari.setPassword(config.mysqlPassword());
        hikari.setMaximumPoolSize(config.mysqlPoolSize());
        hikari.setMinimumIdle(Math.min(2, config.mysqlPoolSize()));
        hikari.setMaxLifetime(1_800_000L);
        hikari.setConnectionTestQuery("SELECT 1");
        hikari.addDataSourceProperty("cachePrepStmts", "true");
        hikari.addDataSourceProperty("prepStmtCacheSize", "250");
        hikari.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        hikari.addDataSourceProperty("useServerPrepStmts", "true");
        return hikari;
    }

    @Override
    protected String playerUpsertSql() {
        return """
                INSERT INTO players (uuid, username, time_seconds, is_banned, ban_reason,
                                     last_seen, created_at, total_stolen, deaths)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    username     = VALUES(username),
                    time_seconds = VALUES(time_seconds),
                    is_banned    = VALUES(is_banned),
                    ban_reason   = VALUES(ban_reason),
                    last_seen    = VALUES(last_seen),
                    total_stolen = VALUES(total_stolen),
                    deaths       = VALUES(deaths)
                """;
    }
}
