# 02 — ARCHITECTURE & DATABASE SCHEMA

Technical blueprint. Gameplay numbers live in `01_GAME_DESIGN_AND_MECHANICS.md`.

---

## 1. Runtime topology

```
TimeStealSMPPlugin (JavaPlugin)
 ├── ConfigManager ── config.yml (beacon coords, tuning)
 ├── Messages ─────── messages.yml (MiniMessage)
 ├── StorageFactory → AbstractSqlStorage (HikariCP)
 │                     ├── SQLiteStorage  (plugins/TimestealSMP/timesteal.db)
 │                     └── MySQLStorage
 ├── TimeManager ──── Map<UUID, PlayerTimeData> + async 1s tick + 5m batch save
 ├── CombatManager ── tags (UUID→attacker, expiry) + anti-farm pair map
 ├── HudManager ───── ActionBar + scoreboard teams
 ├── ItemManager ──── ItemFactory + recipes + withdraw/consume/transfer
 ├── BeaconManager ── Ritual map + ReviveGui
 └── QuestManager ─── global rotation + personal contracts + GUI
```

Managers are plain classes constructed in `onEnable()`, exposed by getters on the plugin. No DI framework.

Startup order:
1. `saveDefaultConfig()`, `saveDefaultResource("messages.yml")`.
2. `ConfigManager`, `Messages`.
3. `StorageFactory.create(...)` → `storage.init()` (sync; DDL).
4. `CombatManager.loadCooldowns()` (async, non-blocking).
5. `TimeManager`, `HudManager`, `ItemManager`, `BeaconManager`, `QuestManager`.
6. Register listeners, commands, tab completers.
7. `itemManager.registerRecipes()`.
8. `timeManager.start()` (async tick + main HUD tick + async batch save).
9. `questManager.start()` (rotation timers + sweep).

Shutdown order (reverse):
1. `questManager.shutdown()` → unregister all quest listeners and persist personal contracts.
2. `beaconManager.shutdown()` → cancel all rituals (no consumption).
3. `timeManager.shutdown()` → cancel tasks, sync-save **all online** data.
4. `storage.close()`.

---

## 2. SQL schema

Dialect notes: use portable types (`VARCHAR`, `BIGINT`, `BOOLEAN`, `INTEGER`, `TEXT`). SQLite treats
`BOOLEAN` as INTEGER; MySQL as TINYINT(1). No auto-increment needed. All DDL is
`CREATE TABLE IF NOT EXISTS` and is executed at startup.

### 2.1 `players`
```sql
CREATE TABLE IF NOT EXISTS players (
    uuid          VARCHAR(36)  NOT NULL PRIMARY KEY,
    username      VARCHAR(32)  NOT NULL,
    time_seconds  BIGINT       NOT NULL,
    is_banned     BOOLEAN      NOT NULL DEFAULT FALSE,
    ban_reason    VARCHAR(255) NULL,
    last_seen     BIGINT       NOT NULL,          -- epoch millis
    created_at    BIGINT       NOT NULL,          -- epoch millis
    total_stolen  BIGINT       NOT NULL DEFAULT 0,
    deaths        INTEGER      NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_players_banned ON players (is_banned);
CREATE INDEX IF NOT EXISTS idx_players_time   ON players (time_seconds);
```

### 2.2 `steal_cooldowns`
```sql
CREATE TABLE IF NOT EXISTS steal_cooldowns (
    killer_uuid VARCHAR(36) NOT NULL,
    victim_uuid VARCHAR(36) NOT NULL,
    last_steal  BIGINT      NOT NULL,             -- epoch millis
    PRIMARY KEY (killer_uuid, victim_uuid)
);
```

### 2.3 `personal_quests`
```sql
CREATE TABLE IF NOT EXISTS personal_quests (
    uuid         VARCHAR(36) NOT NULL PRIMARY KEY,
    quest_id     VARCHAR(64) NOT NULL,
    assigned_at  BIGINT      NOT NULL,
    expires_at   BIGINT      NOT NULL,
    progress     INTEGER     NOT NULL DEFAULT 0,
    target       INTEGER     NOT NULL,
    completed    BOOLEAN     NOT NULL DEFAULT FALSE,
    state_data   TEXT        NULL                  -- quest-specific serialization
);
```

### 2.4 `server_state` (global quest rotation persistence)
```sql
CREATE TABLE IF NOT EXISTS server_state (
    state_key   VARCHAR(64) NOT NULL PRIMARY KEY,
    state_value TEXT        NULL
);
```
Keys used: `global_quest_id`, `global_quest_started_at`, `global_quest_last_id`.

### 2.5 Reference `schema.sql`
`src/main/resources/schema.sql` mirrors this DDL for operators; the plugin does not execute the file
(it executes the same statements from `AbstractSqlStorage#createTables`).

---

## 3. HikariCP configuration

### 3.1 Common
| Setting | Value |
|---|---|
| `poolName` | `TimestealSMP-Pool` |
| `driverClassName` | `org.sqlite.JDBC` or `com.mysql.cj.jdbc.Driver` |
| `connectionTimeout` | 10,000 ms |
| `validationTimeout` | 5,000 ms |
| `initializationFailTimeout` | 10,000 ms |
| `maxLifetime` | 30 min (MySQL); 0 (SQLite) |
| `leakDetectionThreshold` | 30,000 ms |

### 3.2 SQLite
- JDBC: `jdbc:sqlite:<dataFolder>/timesteal.db`
- `maximumPoolSize = 1` (serialises writes, avoids `SQLITE_BUSY`)
- `connectionTestQuery = SELECT 1`
- `dataSourceProperties`: `journal_mode=WAL`, `synchronous=NORMAL`, `busy_timeout=5000`,
  `foreign_keys=on` (applied via `PRAGMA` on pool init where supported).
- File parent directory created before pool startup.

### 3.3 MySQL
- JDBC: `jdbc:mysql://<host>:<port>/<database>?useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=utf8&serverTimezone=UTC`
- `maximumPoolSize = config (default 10)`
- `minimumIdle = 2`
- Credentials from `config.yml` (never logged).

### 3.4 Statement hygiene
- Every JDBC call uses try-with-resources (`Connection`, `PreparedStatement`, `ResultSet`).
- Batch save uses one connection, `setAutoCommit(false)`, `addBatch`, `executeBatch`, `commit`.
- All methods in `Storage` are called from async scheduler contexts, except startup DDL and shutdown flush.

---

## 4. Thread-safety rules (non-negotiable)

| Work | Thread |
|---|---|
| JDBC / HikariCP queries (load, save, ban, cooldowns, quests) | **Async** (`runTaskAsynchronously`) |
| Timer arithmetic | async tick on `AtomicLong`, cache is `ConcurrentHashMap` |
| ActionBar, chat, sounds, particles, scoreboard, inventories, lightning, kicks | **Main thread only** |
| Death/combat/quest Bukkit events | main thread (Bukkit events) |
| Offline drain computation | pre-login (async) reads cache + computes; DB save async |
| `/time`, `/quest`, `/timesteal` handlers | main thread (commands); DB writes dispatched async |
| Plugin disable flush | main thread **blocking** (server is stopping) |

Rules of thumb:
- Never iterate `Bukkit.getOnlinePlayers()` from an async task. Maintain
  `ConcurrentHashMap.newKeySet()` of online UUIDs in `TimeManager`.
- Async tasks only mutate `PlayerTimeData` (thread-safe fields) and enqueue main-thread work via
  `Bukkit.getScheduler().runTask(plugin, ...)`.
- Never pass live `Player`/`ItemStack`/`World` objects into an async closure and call API methods there.
  Capture immutable values (UUID, Location clone, ItemStack clone if needed for drops on main).
- All storage methods return data or void; callbacks that touch Bukkit are marshalled to main.

`PlayerTimeData` fields:
```java
UUID uuid; String username;
AtomicLong timeSeconds;      // clamp >= 0
volatile boolean banned;
volatile String banReason;
volatile long lastSeen;      // epoch ms
volatile long totalStolen;
volatile int deaths;
AtomicBoolean eliminated;    // one-shot guard (not persisted)
AtomicBoolean online;        // runtime only
```

---

## 5. PDC contract

Namespace: `NamespacedKey(plugin, key)` → `timestealsmp:<key>`.

| Key | PersistentDataType | Written by | Read by |
|---|---|---|---|
| `item_type` | STRING | ItemFactory | ItemListener, InventoryGuardListener, ItemFactory validation |
| `stored_seconds` | LONG | withdraw | ItemListener (bottle use) |
| `item_uid` | STRING | ItemFactory | audit logs, GUI lore |
| `timestone` | BYTE (1) | ItemFactory | BeaconListener/ItemListener |
| `timestone_shard` | BYTE (1) | ItemFactory | recipe verification, ItemListener |
| `crafted` | BYTE (1) | ItemFactory | guard (optional) |

Validation algorithm (`ItemFactory#typeOf(ItemStack)`):
1. Null/air → empty.
2. Read `item_type`; if absent → empty (legacy explicit tags `timestone`/`timestone_shard` accepted).
3. Match enum → expected `Material`; mismatch → empty + warn.
4. For TIME_BOTTLE, require `stored_seconds > 0` for consumption.
5. Never parse display name or lore.

---

## 6. Event listener lifecycle

Permanent listeners (registered in `onEnable`, unregistered by Bukkit on disable):
- `PlayerConnectionListener` (pre-login/join/quit)
- `CombatListener` (damage tags)
- `DeathListener` (death penalties)
- `ItemListener` (interact/consume)
- `InventoryGuardListener` (crafting matrix, anvil, grindstone, smithing)
- `BeaconListener` (beacon interaction)
- `QuestGui` / `ReviveGui` implement `InventoryHolder`; their click handling is a permanent listener
  (`InventoryClickEvent`) that dispatches only for their holder types.

Dynamic quest listeners (registered **only while active**):
- `QuestManager.activate(quest)` → `Bukkit.getPluginManager().registerEvents(quest, plugin)`.
- `QuestManager.deactivate(quest)` → `HandlerList.unregisterAll(quest)`, persist.
- Personal quests are keyed by owner UUID; one active instance per player.
- On quit: deactivate + persist; on join: reactivate if unexpired.
- On plugin disable: deactivate every active quest.

Global quest announcements:
- Start and completion are chat broadcasts only; no persistent BossBar is shown.
- Live progress/remaining time is available through the `/quest` GUI.

Inventory GUI lifecycle:
- `QuestGui` renders on open; refresh button re-renders.
- `ReviveGui` loads banned list async, then opens on main; clicking a head closes and starts ritual.
- All click events cancelled to prevent item extraction.

---

## 7. Scheduling map

| Task | Repeat | Thread | Owner |
|---|---|---|---|
| Timer decrement | 20 ticks (1s) | async | TimeManager |
| HUD refresh | 20 ticks (1s) | main | TimeManager → HudManager |
| Batch save | 300s | async | TimeManager |
| Combat tag cleanup | 20 ticks | main (map is concurrent, cheap) | CombatManager |
| Ritual particles/progress | 5 ticks | main | BeaconManager (`animationTick`; idle aura when no ritual) |
| Global quest tick | 20 ticks | main | QuestManager |
| Global rotation | 60 min | main timer | QuestManager |
| Personal assignment sweep | 60s | main → async load | QuestManager |
| Cooldown preload | once on enable | async | CombatManager |

All task IDs are retained and cancelled in shutdown.

---

## 8. Error handling

- Storage init failure → plugin logs severe and disables itself (fail fast; no data loss risk).
- Individual query failure → log warning with operation + UUID, continue; never crash the tick loop.
- Missing player row on join → create in memory, insert async.
- Missing/corrupt `config.yml` values → typed defaults with a warning.
- Corrupt quest state string → treat as empty state, log at FINE.
- Invalid beacon location → interaction error message; no exception.
- Slot/item full on reward → drop naturally at player location on main thread.
- Elimination while storage down → still ban in memory and kick; retry save on next batch.

---

## 9. Security / abuse checklist

- [x] Banned check at pre-login (not just join).
- [x] PDC-only item identity; lore/name spoof rejected.
- [x] Anvil/grindstone/smithing blocked for custom items.
- [x] Crafting blocked when custom items would satisfy a non-plugin recipe (Beacon exploit).
- [x] Withdraw deducts before item creation; leaves configurable minimum.
- [x] Bottle consume removes item before granting time.
- [x] Anti-farm per ordered UUID pair, 2h.
- [x] Ritual re-validates offerings at completion.
- [x] Quest reward guarded by `AtomicBoolean`.
- [x] All inventory GUIs cancelled on click.
- [x] No NMS; no unsafe async Bukkit calls.
