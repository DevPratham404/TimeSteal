# 00 — PROJECT INDEX (Master Map)

**Project:** TimestealSMP
**Type:** PaperMC plugin (Java 21, Maven)
**Root:** `/Users/prathamsingh/Development/Projects/TimestealSMP`
**Base package:** `com.timesteal.smp`
**Main class:** `com.timesteal.smp.TimeStealSMPPlugin`
**Last updated:** Milestone 8 (final QA — 49 source files, build verified)

---

## 1. What lives in each `.context/` file

| File | Purpose | Update trigger |
|---|---|---|
| `00_PROJECT_INDEX.md` | Master repository map, package structure, and a one-line responsibility for every `.java`, `.yml`, `.sql` file. | Every time a class/resource is added, renamed, or deleted. |
| `01_GAME_DESIGN_AND_MECHANICS.md` | Single source of truth for gameplay: exact timers, math, recipes, PDC keys, quest rules, edge cases. | Any balance/mechanics change. |
| `02_ARCHITECTURE_AND_SCHEMA.md` | Technical blueprint: SQL schemas, HikariCP, thread-safety, PDC contract, listener lifecycle. | Any storage/threading/API-contract change. |
| `03_TASK_BOARD.md` | Kanban tracker (`IN PROGRESS`, `TODO`, `DONE`), atomic testable milestones. Exactly one task IN PROGRESS. | Before and after every milestone. |
| `04_CONFIG_AND_COMMANDS.md` | Admin/player reference: full `config.yml`, `messages.yml`, commands, tab-completion, permissions. | Any command/config/message change. |
| `05_DEVLOG_AND_DECISIONS.md` | Memory log: decisions, dependency versions, build errors, fixes, verification results. | Every architectural choice and build run. |

**Execution rule:** read this file + `03_TASK_BOARD.md` at the start of every work session. Update
`03_TASK_BOARD.md`, this index, and `05_DEVLOG_AND_DECISIONS.md` after each milestone, then run
`mvn clean package` before starting the next milestone.

---

## 2. Package structure (`com.timesteal.smp.*`)

```
com.timesteal.smp
├── TimeStealSMPPlugin.java          Plugin entrypoint, service wiring, lifecycle
├── config
│   ├── ConfigManager.java           Typed access to config.yml + beacon/ritual settings
│   └── Messages.java                MiniMessage loading/parsing/sending from messages.yml
├── storage
│   ├── Storage.java                 Storage SPI (players, bans, cooldowns, quests, state)
│   ├── AbstractSqlStorage.java      Shared SQL/HikariCP implementation
│   ├── SQLiteStorage.java           SQLite dialect + file path bootstrap
│   ├── MySQLStorage.java            MySQL dialect + connection URL
│   ├── StorageFactory.java          Creates SQLite or MySQL backend from config
│   └── model
│       ├── PlayerTimeData.java      Mutable per-player cache row (AtomicLong time)
│       ├── BannedPlayer.java        UUID/name/last-seen record for revive GUI
│       ├── PersonalQuestData.java   Persisted personal-contract row
│       └── DeathCause.java          Enum: PVP, ENVIRONMENT, COMBAT_LOG, ZERO_TIME
├── time
│   ├── TimeManager.java             Timer cache, async 1s tick, offline drain, death/steal, bans
│   └── TimeFormatter.java           `01d 14h 22m 09s` formatting + color thresholds
├── combat
│   └── CombatManager.java           30s combat tags, last attacker, anti-farm pair cooldowns
├── hud
│   └── HudManager.java              ActionBar + scoreboard-team nametag time display
├── items
│   ├── ItemKeys.java                All NamespacedKeys + PDC contract constants
│   ├── CustomItemType.java          TIME_BOTTLE, CHRONO_VIAL, TIMESTONE, TIMESTONE_SHARD
│   ├── ItemFactory.java             Builds PDC-tagged items, lore, glint, recipes
│   └── ItemManager.java             Withdraw, consume bottle, transfer vial, recipe registration
├── beacon
│   ├── BeaconManager.java           Beacon location, self/revive rituals, particles, cancel rules
│   ├── Ritual.java                  In-flight ritual state (owner, target, type, ticks)
│   └── ReviveGui.java               Banned-player selection Inventory GUI
├── quest
│   ├── Quest.java                   Abstract dynamic-listener quest (progress, serialize, tick)
│   ├── QuestTier.java               GLOBAL / PERSONAL
│   ├── QuestManager.java            Global rotation, personal assignment, listeners, rewards
│   ├── QuestGui.java                `/quest` dual-tier progress GUI
│   ├── global
│   │   ├── BountyHunterQuest.java   Survive 5 min with Glowing
│   │   ├── DragonSlayerQuest.java   Deal 150 damage to Ender Dragon
│   │   ├── MobMassacreQuest.java    Kill 50 hostile mobs
│   │   ├── NetherSprinterQuest.java Reach Y=120 in the Nether
│   │   └── TreasureSeekerQuest.java First Ancient Debris mined
│   └── personal
│       ├── PersonalQuest.java        Base contract (owner-filtered listener)
│       ├── CrossbowMarksmanQuest.java  Kill a player with a crossbow
│       ├── VillagerTycoonQuest.java    Trade with 5 unique villagers
│       ├── EndermanHunterQuest.java    Kill 25 Endermen
│       ├── MasterBrewerQuest.java      Brew 5 splash potions
│       ├── DeepDiverQuest.java         Mine 12 diamond ore
│       └── NetherStriderQuest.java     Travel 2,000 blocks in the Nether
├── listeners
│   ├── PlayerConnectionListener.java Join/pre-login/quit, offline drain, HUD & quest wiring
│   ├── CombatListener.java           PvP damage tags + projectile shooter resolution
│   ├── DeathListener.java            PvP steal / environment burn / zero-time eliminations
│   ├── ItemListener.java             Bottle/vial/timestone interactions + recipe guards
│   ├── InventoryGuardListener.java   Anti-anvil/grindstone/smithing exploit guards
│   ├── BeaconListener.java           Beacon right-click / shift-right-click ritual entry
│   └── QuestGuiListener.java         Read-only `/quest` GUI refresh click
└── commands
    ├── TimeCommand.java              `/time`, `/time withdraw`, `/time check`
    ├── QuestCommand.java             `/quest`
    └── TimeStealCommand.java         `/timesteal admin ...` + reload
```

---

## 3. Live file tree (responsibility map)

### Build & resources
| Path | Responsibility |
|---|---|
| `pom.xml` | Maven build: Java 21, Paper API 1.21.11, HikariCP, SQLite JDBC, MySQL Connector/J, JUnit 5, shade plugin; declares MIT license and project SCM. |
| `README.md` | Public GitHub overview: features, install, commands, permissions, config, structure, badges. |
| `LICENSE` | MIT license (Copyright 2026 DevPratham404). |
| `CONTRIBUTING.md` | Contribution workflow, setup, coding guidelines, and bug-report template. |
| `CHANGELOG.md` | Keep-a-Changelog history; tracks `v1.0.0` and unreleased changes. |
| `.github/workflows/build.yml` | GitHub Actions CI: builds and tests on Java 21, uploads the plugin jar. |
| `.gitignore` | Excludes build output, IDE files, logs, local server data, and local databases. |
| `src/main/resources/plugin.yml` | Plugin metadata, commands, permissions, API version. |
| `src/main/resources/config.yml` | All tunable gameplay/storage/HUD values. |
| `src/main/resources/messages.yml` | MiniMessage player/admin strings. |
| `src/main/resources/schema.sql` | Reference DDL mirror of `AbstractSqlStorage` (documentation only). |

### Java (planned → will be marked ✅ as created)
| Path | Responsibility |
|---|---|
| `TimeStealSMPPlugin.java` | Constructs managers, starts/stops timer and quest schedulers, saves on disable. |
| `config/ConfigManager.java` | Reads/saves config with sane fallbacks; beacon coordinate persistence. |
| `config/Messages.java` | Loads messages.yml, prefix handling, MiniMessage + placeholder rendering. |
| `storage/Storage.java` | Async CRUD SPI. |
| `storage/AbstractSqlStorage.java` | HikariCP pool + DDL + SQL CRUD. |
| `storage/SQLiteStorage.java` | SQLite file backend. |
| `storage/MySQLStorage.java` | MySQL backend. |
| `storage/StorageFactory.java` | Backend selection. |
| `storage/model/PlayerTimeData.java` | Thread-safe timer row. |
| `storage/model/BannedPlayer.java` | Banned roster projection. |
| `storage/model/PersonalQuestData.java` | Personal contract persistence row. |
| `storage/model/DeathCause.java` | Elimination cause enum (PVP/ENVIRONMENT/COMBAT_LOG/ZERO_TIME). |
| `time/TimeManager.java` | Core economy: tick, offline drain, death/steal, elimination. |
| `time/TimeFormatter.java` | Format/color thresholds. |
| `combat/CombatManager.java` | Combat tag + anti-farm cooldown state. |
| `hud/HudManager.java` | ActionBar + team nametag updates. |
| `items/ItemKeys.java` | PDC key contract. |
| `items/CustomItemType.java` | Item enum + material mapping. |
| `items/ItemFactory.java` | Item construction + crafting recipes. |
| `items/ItemManager.java` | Item interactions/economy operations. |
| `beacon/BeaconManager.java` | Ritual lifecycle, particles, rewards, revive. |
| `beacon/Ritual.java` | Ritual state object. |
| `beacon/ReviveGui.java` | Banned-player GUI holder. |
| `quest/Quest.java` | Base quest/listener lifecycle. |
| `quest/QuestTier.java` | Tier enum. |
| `quest/QuestManager.java` | Rotation, assignment, listener registry, rewards. |
| `quest/QuestGui.java` | Dual-tier GUI rendering. |
| `quest/global/*.java` | Five global quests. |
| `quest/personal/PersonalQuest.java` | Owner-filtered personal contract base. |
| `quest/personal/*.java` | Six personal contracts (crossbow, villager, enderman, brewer, diver, strider). |
| `listeners/PlayerConnectionListener.java` | Connection lifecycle integration. |
| `listeners/CombatListener.java` | PvP tag wiring. |
| `listeners/DeathListener.java` | Death penalty wiring. |
| `listeners/ItemListener.java` | Custom item use. |
| `listeners/InventoryGuardListener.java` | Anvil/grindstone/smithing exploit protection. |
| `listeners/BeaconListener.java` | Beacon interaction routing. |
| `listeners/QuestGuiListener.java` | Quest GUI click guard and refresh handling. |
| `commands/TimeCommand.java` | Player time command. |
| `commands/QuestCommand.java` | Quest GUI command. |
| `commands/TimeStealCommand.java` | Admin command tree. |

> This tree must be kept current: when a class is added, append its path + one-line responsibility here.

---

## 4. Build / verification commands

```bash
cd /Users/prathamsingh/Development/Projects/TimestealSMP
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home mvn clean package
```

Output: `target/TimestealSMP-1.0.0.jar` (shaded, drop-in `plugins/`).

---

## 5. Invariants

- Java 21 bytecode (`<release>21</release>`).
- Paper API only; no NMS/CraftBukkit imports.
- All Bukkit world/player/inventory calls on the main thread.
- All HikariCP/JDBC calls off the main thread, except startup schema init and shutdown flush.
- Exactly one `IN PROGRESS` item in `03_TASK_BOARD.md`.
- Every custom item is identified by PDC, never by display name/lore alone.
