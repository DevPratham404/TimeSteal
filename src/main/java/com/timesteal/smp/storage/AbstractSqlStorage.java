package com.timesteal.smp.storage;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.timesteal.smp.storage.model.BannedPlayer;
import com.timesteal.smp.storage.model.PersonalQuestData;
import com.timesteal.smp.storage.model.PlayerTimeData;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;

/**
 * Shared HikariCP + JDBC implementation. All public async methods are executed
 * on a dedicated daemon executor; Bukkit is never touched here.
 */
public abstract class AbstractSqlStorage implements Storage {

    protected final TimeStealSMPPlugin plugin;
    protected final ConfigManager config;
    private HikariDataSource dataSource;
    private ExecutorService dbExecutor;

    protected AbstractSqlStorage(TimeStealSMPPlugin plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
    }

    protected abstract HikariConfig hikariConfig();

    /** Dialect-specific upsert for the players table. */
    protected abstract String playerUpsertSql();

    @Override
    public void init() throws Exception {
        AtomicInteger threadCounter = new AtomicInteger();
        this.dbExecutor = Executors.newFixedThreadPool(4, runnable -> {
            Thread thread = new Thread(runnable,
                    "TimestealSMP-DB-" + threadCounter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });

        HikariConfig hikari = hikariConfig();
        hikari.setPoolName("TimestealSMP-Pool");
        hikari.setConnectionTimeout(10_000L);
        hikari.setValidationTimeout(5_000L);
        hikari.setInitializationFailTimeout(10_000L);
        hikari.setLeakDetectionThreshold(30_000L);
        hikari.setAutoCommit(true);

        try {
            this.dataSource = new HikariDataSource(hikari);
            createTables();
            plugin.getLogger().info("Storage initialised (" + getClass().getSimpleName() + ").");
        } catch (Exception exception) {
            close();
            throw exception;
        }
    }

    private void createTables() throws SQLException {
        String[] ddl = {
                """
                CREATE TABLE IF NOT EXISTS players (
                    uuid          VARCHAR(36)  NOT NULL PRIMARY KEY,
                    username      VARCHAR(32)  NOT NULL,
                    time_seconds  BIGINT       NOT NULL,
                    is_banned     BOOLEAN      NOT NULL DEFAULT FALSE,
                    ban_reason    VARCHAR(255) NULL,
                    last_seen     BIGINT       NOT NULL,
                    created_at    BIGINT       NOT NULL,
                    total_stolen  BIGINT       NOT NULL DEFAULT 0,
                    deaths        INTEGER      NOT NULL DEFAULT 0
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS steal_cooldowns (
                    killer_uuid VARCHAR(36) NOT NULL,
                    victim_uuid VARCHAR(36) NOT NULL,
                    last_steal  BIGINT      NOT NULL,
                    PRIMARY KEY (killer_uuid, victim_uuid)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS personal_quests (
                    uuid         VARCHAR(36) NOT NULL PRIMARY KEY,
                    quest_id     VARCHAR(64) NOT NULL,
                    assigned_at  BIGINT      NOT NULL,
                    expires_at   BIGINT      NOT NULL,
                    progress     INTEGER     NOT NULL DEFAULT 0,
                    target       INTEGER     NOT NULL,
                    completed    BOOLEAN     NOT NULL DEFAULT FALSE,
                    state_data   TEXT        NULL
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS server_state (
                    state_key   VARCHAR(64) NOT NULL PRIMARY KEY,
                    state_value TEXT        NULL
                )
                """
        };

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            for (String sql : ddl) {
                statement.executeUpdate(sql);
            }
        }
    }

    // ── async helpers ───────────────────────────────────────────────────────

    @FunctionalInterface
    protected interface SqlWork<T> {
        T run() throws SQLException;
    }

    @FunctionalInterface
    protected interface SqlAction {
        void run() throws SQLException;
    }

    protected <T> CompletableFuture<T> supply(SqlWork<T> work) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return work.run();
            } catch (SQLException exception) {
                plugin.getLogger().log(Level.WARNING, "Database query failed", exception);
                throw new CompletionException(exception);
            }
        }, dbExecutor);
    }

    protected CompletableFuture<Void> run(SqlAction action) {
        return CompletableFuture.runAsync(() -> {
            try {
                action.run();
            } catch (SQLException exception) {
                plugin.getLogger().log(Level.WARNING, "Database update failed", exception);
                throw new CompletionException(exception);
            }
        }, dbExecutor);
    }

    // ── players ─────────────────────────────────────────────────────────────

    @Override
    public CompletableFuture<Optional<PlayerTimeData>> loadPlayer(UUID uuid, String username) {
        return supply(() -> {
            String sql = "SELECT uuid, username, time_seconds, is_banned, ban_reason, last_seen, "
                    + "total_stolen, deaths FROM players WHERE uuid = ?";
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, uuid.toString());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return Optional.empty();
                    }
                    String storedName = result.getString("username");
                    PlayerTimeData data = new PlayerTimeData(
                            UUID.fromString(result.getString("uuid")),
                            storedName,
                            result.getLong("time_seconds"),
                            result.getBoolean("is_banned"),
                            result.getString("ban_reason"),
                            result.getLong("last_seen"),
                            result.getLong("total_stolen"),
                            result.getInt("deaths")
                    );
                    if (username != null && !username.isBlank() && !username.equals(storedName)) {
                        try (PreparedStatement rename = connection.prepareStatement(
                                "UPDATE players SET username = ? WHERE uuid = ?")) {
                            rename.setString(1, username);
                            rename.setString(2, uuid.toString());
                            rename.executeUpdate();
                        }
                        data.username(username);
                    }
                    return Optional.of(data);
                }
            }
        });
    }

    @Override
    public CompletableFuture<Void> savePlayer(PlayerTimeData data) {
        return run(() -> {
            try (Connection connection = dataSource.getConnection()) {
                upsertPlayer(connection, data);
            }
        });
    }

    @Override
    public CompletableFuture<Void> savePlayers(Collection<PlayerTimeData> players) {
        return run(() -> savePlayersBlocking(players, true));
    }

    @Override
    public void savePlayerNow(PlayerTimeData data) {
        try (Connection connection = dataSource.getConnection()) {
            upsertPlayer(connection, data);
        } catch (SQLException exception) {
            plugin.getLogger().log(Level.SEVERE, "Shutdown save failed for " + data.uuid(), exception);
        }
    }

    @Override
    public void savePlayersNow(Collection<PlayerTimeData> players) {
        try {
            savePlayersBlocking(players, false);
        } catch (SQLException exception) {
            plugin.getLogger().log(Level.SEVERE, "Shutdown batch save failed", exception);
        }
    }

    private void savePlayersBlocking(Collection<PlayerTimeData> players, boolean transactional) throws SQLException {
        if (players.isEmpty()) {
            return;
        }
        try (Connection connection = dataSource.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            if (transactional) {
                connection.setAutoCommit(false);
            }
            try (PreparedStatement statement = connection.prepareStatement(playerUpsertSql())) {
                for (PlayerTimeData data : players) {
                    bindPlayer(statement, data);
                    statement.addBatch();
                }
                statement.executeBatch();
                if (transactional) {
                    connection.commit();
                }
            } catch (SQLException exception) {
                if (transactional) {
                    connection.rollback();
                }
                throw exception;
            } finally {
                if (transactional) {
                    connection.setAutoCommit(previousAutoCommit);
                }
            }
        }
    }

    private void upsertPlayer(Connection connection, PlayerTimeData data) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(playerUpsertSql())) {
            bindPlayer(statement, data);
            statement.executeUpdate();
        }
    }

    private void bindPlayer(PreparedStatement statement, PlayerTimeData data) throws SQLException {
        statement.setString(1, data.uuid().toString());
        statement.setString(2, data.username() == null ? "" : data.username());
        statement.setLong(3, data.timeSeconds());
        statement.setBoolean(4, data.banned());
        if (data.banReason() == null) {
            statement.setNull(5, java.sql.Types.VARCHAR);
        } else {
            statement.setString(5, data.banReason());
        }
        statement.setLong(6, data.lastSeen());
        statement.setLong(7, System.currentTimeMillis());
        statement.setLong(8, data.totalStolen());
        statement.setInt(9, data.deaths());
    }

    @Override
    public CompletableFuture<Void> updateBan(UUID uuid,
                                             String username,
                                             boolean banned,
                                             String reason,
                                             long timeSeconds,
                                             long lastSeen) {
        return run(() -> {
            try (Connection connection = dataSource.getConnection()) {
                String update = "UPDATE players SET is_banned = ?, ban_reason = ?, time_seconds = ?, "
                        + "last_seen = ? WHERE uuid = ?";
                try (PreparedStatement statement = connection.prepareStatement(update)) {
                    statement.setBoolean(1, banned);
                    if (reason == null) {
                        statement.setNull(2, java.sql.Types.VARCHAR);
                    } else {
                        statement.setString(2, reason);
                    }
                    statement.setLong(3, Math.max(0L, timeSeconds));
                    statement.setLong(4, lastSeen);
                    statement.setString(5, uuid.toString());
                    if (statement.executeUpdate() > 0) {
                        return;
                    }
                }
                String insert = "INSERT INTO players (uuid, username, time_seconds, is_banned, "
                        + "ban_reason, last_seen, created_at, total_stolen, deaths) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, 0, 0)";
                try (PreparedStatement statement = connection.prepareStatement(insert)) {
                    statement.setString(1, uuid.toString());
                    statement.setString(2, username == null ? "" : username);
                    statement.setLong(3, Math.max(0L, timeSeconds));
                    statement.setBoolean(4, banned);
                    if (reason == null) {
                        statement.setNull(5, java.sql.Types.VARCHAR);
                    } else {
                        statement.setString(5, reason);
                    }
                    statement.setLong(6, lastSeen);
                    statement.setLong(7, System.currentTimeMillis());
                    statement.executeUpdate();
                }
            }
        });
    }

    @Override
    public CompletableFuture<List<BannedPlayer>> loadBanned() {
        return supply(() -> {
            String sql = "SELECT uuid, username, ban_reason, last_seen FROM players "
                    + "WHERE is_banned = 1 ORDER BY last_seen DESC";
            List<BannedPlayer> banned = new ArrayList<>();
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    try {
                        banned.add(new BannedPlayer(
                                UUID.fromString(result.getString("uuid")),
                                result.getString("username"),
                                result.getString("ban_reason"),
                                result.getLong("last_seen")
                        ));
                    } catch (IllegalArgumentException ignored) {
                        plugin.getLogger().warning("Skipping malformed player UUID in bans table.");
                    }
                }
            }
            return banned;
        });
    }

    // ── cooldowns ───────────────────────────────────────────────────────────

    @Override
    public CompletableFuture<Map<String, Long>> loadCooldowns() {
        return supply(() -> {
            Map<String, Long> cooldowns = new HashMap<>();
            String sql = "SELECT killer_uuid, victim_uuid, last_steal FROM steal_cooldowns";
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    String key = result.getString("killer_uuid") + ":" + result.getString("victim_uuid");
                    cooldowns.put(key, result.getLong("last_steal"));
                }
            }
            return cooldowns;
        });
    }

    @Override
    public CompletableFuture<Void> saveCooldown(UUID killer, UUID victim, long at) {
        return run(() -> {
            try (Connection connection = dataSource.getConnection()) {
                String update = "UPDATE steal_cooldowns SET last_steal = ? "
                        + "WHERE killer_uuid = ? AND victim_uuid = ?";
                try (PreparedStatement statement = connection.prepareStatement(update)) {
                    statement.setLong(1, at);
                    statement.setString(2, killer.toString());
                    statement.setString(3, victim.toString());
                    if (statement.executeUpdate() > 0) {
                        return;
                    }
                }
                String insert = "INSERT INTO steal_cooldowns (killer_uuid, victim_uuid, last_steal) "
                        + "VALUES (?, ?, ?)";
                try (PreparedStatement statement = connection.prepareStatement(insert)) {
                    statement.setString(1, killer.toString());
                    statement.setString(2, victim.toString());
                    statement.setLong(3, at);
                    statement.executeUpdate();
                }
            }
        });
    }

    // ── personal quests ─────────────────────────────────────────────────────

    @Override
    public CompletableFuture<Void> savePersonalQuest(PersonalQuestData data) {
        return run(() -> {
            try (Connection connection = dataSource.getConnection()) {
                String update = "UPDATE personal_quests SET quest_id = ?, assigned_at = ?, "
                        + "expires_at = ?, progress = ?, target = ?, completed = ?, state_data = ? "
                        + "WHERE uuid = ?";
                try (PreparedStatement statement = connection.prepareStatement(update)) {
                    statement.setString(1, data.questId());
                    statement.setLong(2, data.assignedAt());
                    statement.setLong(3, data.expiresAt());
                    statement.setInt(4, data.progress());
                    statement.setInt(5, data.target());
                    statement.setBoolean(6, data.completed());
                    if (data.stateData() == null) {
                        statement.setNull(7, java.sql.Types.VARCHAR);
                    } else {
                        statement.setString(7, data.stateData());
                    }
                    statement.setString(8, data.uuid().toString());
                    if (statement.executeUpdate() > 0) {
                        return;
                    }
                }
                String insert = "INSERT INTO personal_quests (uuid, quest_id, assigned_at, expires_at, "
                        + "progress, target, completed, state_data) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement statement = connection.prepareStatement(insert)) {
                    statement.setString(1, data.uuid().toString());
                    statement.setString(2, data.questId());
                    statement.setLong(3, data.assignedAt());
                    statement.setLong(4, data.expiresAt());
                    statement.setInt(5, data.progress());
                    statement.setInt(6, data.target());
                    statement.setBoolean(7, data.completed());
                    if (data.stateData() == null) {
                        statement.setNull(8, java.sql.Types.VARCHAR);
                    } else {
                        statement.setString(8, data.stateData());
                    }
                    statement.executeUpdate();
                }
            }
        });
    }

    @Override
    public CompletableFuture<Optional<PersonalQuestData>> loadPersonalQuest(UUID uuid) {
        return supply(() -> {
            String sql = "SELECT uuid, quest_id, assigned_at, expires_at, progress, target, "
                    + "completed, state_data FROM personal_quests WHERE uuid = ?";
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, uuid.toString());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(new PersonalQuestData(
                            UUID.fromString(result.getString("uuid")),
                            result.getString("quest_id"),
                            result.getLong("assigned_at"),
                            result.getLong("expires_at"),
                            result.getInt("progress"),
                            result.getInt("target"),
                            result.getBoolean("completed"),
                            result.getString("state_data")
                    ));
                }
            }
        });
    }

    @Override
    public CompletableFuture<Void> deletePersonalQuest(UUID uuid) {
        return run(() -> {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "DELETE FROM personal_quests WHERE uuid = ?")) {
                statement.setString(1, uuid.toString());
                statement.executeUpdate();
            }
        });
    }

    // ── server state ────────────────────────────────────────────────────────

    @Override
    public CompletableFuture<Optional<String>> getState(String key) {
        return supply(() -> {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "SELECT state_value FROM server_state WHERE state_key = ?")) {
                statement.setString(1, key);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return Optional.empty();
                    }
                    return Optional.ofNullable(result.getString("state_value"));
                }
            }
        });
    }

    @Override
    public CompletableFuture<Void> setState(String key, String value) {
        return run(() -> {
            try (Connection connection = dataSource.getConnection()) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE server_state SET state_value = ? WHERE state_key = ?")) {
                    statement.setString(1, value);
                    statement.setString(2, key);
                    if (statement.executeUpdate() > 0) {
                        return;
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO server_state (state_key, state_value) VALUES (?, ?)")) {
                    statement.setString(1, key);
                    statement.setString(2, value);
                    statement.executeUpdate();
                }
            }
        });
    }

    // ── lifecycle ───────────────────────────────────────────────────────────

    @Override
    public void close() {
        if (dbExecutor != null) {
            dbExecutor.shutdown();
            try {
                if (!dbExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    dbExecutor.shutdownNow();
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                dbExecutor.shutdownNow();
            }
        }
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
