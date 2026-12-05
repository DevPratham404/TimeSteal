-- TimestealSMP reference schema (mirrors AbstractSqlStorage#createTables).
-- SQLite and MySQL compatible DDL; indexes omitted for MySQL 8 portability.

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
);

CREATE TABLE IF NOT EXISTS steal_cooldowns (
    killer_uuid VARCHAR(36) NOT NULL,
    victim_uuid VARCHAR(36) NOT NULL,
    last_steal  BIGINT      NOT NULL,
    PRIMARY KEY (killer_uuid, victim_uuid)
);

CREATE TABLE IF NOT EXISTS personal_quests (
    uuid         VARCHAR(36) NOT NULL PRIMARY KEY,
    quest_id     VARCHAR(64) NOT NULL,
    assigned_at  BIGINT      NOT NULL,
    expires_at   BIGINT      NOT NULL,
    progress     INTEGER     NOT NULL DEFAULT 0,
    target       INTEGER     NOT NULL,
    completed    BOOLEAN     NOT NULL DEFAULT FALSE,
    state_data   TEXT        NULL
);

CREATE TABLE IF NOT EXISTS server_state (
    state_key   VARCHAR(64) NOT NULL PRIMARY KEY,
    state_value TEXT        NULL
);
