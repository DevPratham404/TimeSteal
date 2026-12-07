# 05 — DEVLOG & ARCHITECTURAL DECISIONS

Append-only memory log. Newest entries at the top. Record decisions, versions, errors, and fixes.

---

## 2026-12-05 — Repository reload + open-source licensing

### Source of truth
- Re-cloned `git@github.com:DevPratham404/TimeSteal.git` and replaced the local
  non-git copy with the GitHub checkout.
- Upstream additions adopted: configurable MySQL SSL and a JUnit 5 test suite
  (`TimeFormatterTest`, `PlayerTimeDataTest`).

### Repository polish
- Added the **MIT License** (`LICENSE`, Copyright 2026 DevPratham404).
- Added `CONTRIBUTING.md`, `CHANGELOG.md`, and `.github/workflows/build.yml`
  (Java 21 build + tests + artifact upload).
- README now has build/license/Java/Paper badges and a proper license section.
- `pom.xml` now declares the project URL, MIT license, developer, and SCM.

### Build
- `mvn clean package` → **BUILD SUCCESS** (tests pass).

---

## 2026-12-05 — UX polish + GitHub README

### Player experience
- `/time` now prints a clickable tip after the balance, and `/time help` shows a
  clickable command list (run/suggest commands). `help` was added to tab completion.
- Joining sends a one-line clickable tip pointing at `/quest` and `/time`.
- Quest GUI gained a "Your Time" card (slot 40), a close button (45), and a refresh
  button (49), with UI sounds on open/close/refresh.
- Revive GUI gained a close button (49), an open sound, and a selection chime.
- Ritual start and completion now show Adventure titles/subtitles in addition to the
  ActionBar progress bar.

### Maintainability
- `Messages` now loads the bundled `messages.yml` as a fallback. New keys resolve even
  when the server still has an older `messages.yml`, so upgrades do not show raw keys.
- Added a GitHub-ready `README.md` (features, install, commands, permissions, config,
  structure) and a `.gitignore` for build output, IDE files, and local server data.

### Build
- `mvn clean package` → **BUILD SUCCESS** (49 sources).

---

## 2026-12-05 — Magical beacon animation (no resource pack)

### Goal
- Make the Spawn Time Beacon feel like a magic ritual using only vanilla particles,
  sounds, and lighting — no resource pack or custom models.

### Implementation (`BeaconManager`)
- Animation runs on the existing 5-tick ritual task via `animationTick`, so no extra scheduler.
- Idle aura (`spawnIdleAura`): three `END_ROD` motes orbit the beacon with a periodic
  `DUST_COLOR_TRANSITION` pulse; gated by `beacon.idle-particles` (default `true`).
- Start burst (`spawnStartBurst`): shockwave, four rising `END_ROD` arms, `TOTEM_OF_UNDYING`,
  and an amethyst chime.
- Ritual loop (`spawnRitualAnimation`): two counter-rotating color-transition arcs, a rising
  double helix of `DUST`, a shimmering `END_ROD` beam, `ENCHANT` glyphs, `FIREWORK` crown
  sparks, `SOUL_FIRE_FLAME` embers, and a periodic shockwave. Height and pitch scale with
  ritual progress.
- Completion (`celebrate`): three expanding ground rings, a vertical light pillar, a
  `FIREWORK` + `TOTEM_OF_UNDYING` burst, `SOUL_FIRE_FLAME`, and layered sounds
  (firework launch, beacon power select, amethyst chime, totem use, level-up).
- Palettes are type-aware: SELF = gold/aqua, REVIVE = violet/rose.
- All animation stays on the main thread and reuses the ritual task, so there is no extra
  per-tick scheduling cost.

### Build
- `mvn clean package` → **BUILD SUCCESS** (49 sources).

---

## 2026-12-05 — Hotfix: custom items used to craft Beacons

### Issue
- Timestone uses `Material.NETHER_STAR`, so players could place it in the vanilla
  Beacon recipe and obtain a Beacon, bypassing its intended ritual-only use.
- Shards/timestones could similarly satisfy other vanilla recipes.

### Fix
- Added `InventoryGuardListener#onPrepareCraft(PrepareItemCraftEvent)` at `HIGHEST`:
  - if the recipe result is a custom PDC item, allow it (plugin recipes),
  - otherwise, if any crafting-matrix slot contains a custom PDC item, set result to `null`.
- This blocks Beacons and every other vanilla recipe while preserving:
  - 3 Timestone Shards → Timestone,
  - Chrono-Vial recipe (normal ingredients → custom result).
- Existing anvil/grindstone/smithing guards remain unchanged.

### Build
- `mvn clean package` → **BUILD SUCCESS** (49 sources).

---

## 2026-12-05 — Hotfix: MiniMessage placeholders rendered literally

### Root cause
- `messages.yml` templates use `{time}`, `{player}`, etc.
- `Messages#parse` registered Adventure `Placeholder.unparsed("time", …)`, which only
  substitutes the MiniMessage tag `<time>` — not the literal `{time}` token.
- Result: chat, ActionBar, GUI, item lore, and broadcasts displayed raw `{time}` / `{player}`.
- The HUD bypassed `Messages` entirely and did manual string replacement, so it behaved
  differently from the rest of the plugin.

### Fix
- Central renderer `Messages#parse(template, placeholders)` now:
  1. rewrites each supplied `{key}` to `<key>`,
  2. binds the value with `Placeholder.unparsed(key, value)` (tag-safe for player names),
  3. deserializes once with `TagResolver.resolver(...)`.
- Added `Messages#parseParsed` / `componentParsed` using `Placeholder.parsed` for
  plugin-controlled MiniMessage values (HUD color tags).
- Added a safety net: any unresolved `{token}` is removed and logged as a warning,
  so raw braces can never reach players even if a call forgets context.
- `HudManager` now uses `componentParsed("hud.actionbar" / "hud.nametag", …)` instead
  of calling `MiniMessage` directly with hand-rolled `String#replace`.
- Audited all literal message keys/templates referenced from Java; every required
  placeholder is supplied (variable-map call sites checked manually).

### Build
- `mvn clean package` → **BUILD SUCCESS** (49 sources).

---

## 2026-12-05 — Remove global quest BossBar (chat-only announcements)

### Change
- Global quests no longer create or update an Adventure BossBar (it occupied too much
  screen space). Start/completion/expiry remain chat broadcasts; live progress and
  remaining time are available in `/quest`.
- Removed `BossBar` field/import, viewer join/quit handling, per-second updates,
  and `hideBossBar()` from `QuestManager`.
- Removed `quests.global.bossbar` from `config.yml` and `ConfigManager.globalBossBar()`.
- Updated `.context` mechanics/architecture/config docs to match.

### Build
- `mvn clean package` → **BUILD SUCCESS** (49 sources, no BossBar references remaining).
- Test server stopped cleanly; `plugins/TimestealSMP-1.0.0.jar` replaced with the new build
  (sha256 `630346c8…a131a786`). Server left stopped for manual start.

---

## 2026-12-04 — Milestone 8: Command/permission QA, docs reconciliation & release build

### Verified
- Commands: `/time`, `/time withdraw <hours>`, `/time check <player>`, `/quest`,
  `/timesteal admin <setbeacon|unban|settime|give|reload>`.
- Tab completion covers time subcommands, online players, withdraw presets; admin
  subcommands, worlds, online players, item ids, and give amounts.
- Permission gates match `plugin.yml`:
  `timesteal.use`, `timesteal.withdraw`, `timesteal.items.use`, `timesteal.quest`,
  `timesteal.beacon.use`, `timesteal.admin`, `timesteal.*`.
- Automated key audit: all **75** message keys referenced from Java exist in
  `messages.yml`; all **47** config paths referenced by `ConfigManager` exist in `config.yml`.
- YAML parse check passed for `config.yml`, `messages.yml`, and `plugin.yml`.

### Docs reconciliation
- `00_PROJECT_INDEX.md`: removed non-existent `util/` package and `quests.yml`;
  added `quest/personal/PersonalQuest.java`, `listeners/QuestGuiListener.java`,
  and `storage/model/DeathCause.java`; marked final source count.

### Final build
- Command: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home mvn -B clean package`
- Result: **BUILD SUCCESS**, 49 source files.
- Jar: `target/TimestealSMP-1.0.0.jar` (~18 MB shaded); verified it contains
  `plugin.yml`, main class, `QuestManager`, and all six personal contract classes.

### Follow-ups
- Runtime smoke test on a Paper 1.21.x server (join drain, PvP steal, beacon ritual,
  quest rotation) is still recommended; static build/QA only so far.

---

## 2026-12-04 — Milestone 7: Personal 4-hour contracts

### Implemented
- `quest/personal/PersonalQuest` base + six contracts:
  `CrossbowMarksmanQuest`, `VillagerTycoonQuest`, `EndermanHunterQuest`,
  `MasterBrewerQuest`, `DeepDiverQuest`, `NetherStriderQuest`.
- `QuestManager` personal lifecycle:
  - async DB load on join (loading-set dedupe), reactivation if unexpired/incomplete,
  - 60s sweep: assign when missing, warn + replace on expiry, checkpoint progress,
  - completion: Timestone Shard (dropped if full) + 3600s, message + actionbar,
  - next contract assigned 5s after completion, 240m window reset,
  - save on quit/shutdown; loading-set cleanup.
- `VillagerTycoonQuest` persists its unique-villager UUID set via `state_data`.
- `MasterBrewerQuest` credits the last player to open a brewing stand and counts
  `BrewEvent#getResults()` splash potions.
- Storage fix: `savePersonalQuest` update branch now rewrites all row columns, so an
  expired/completed row can be safely replaced by the next contract.

### Build
- 49 sources → **BUILD SUCCESS**.
- Error & fix: Java parsed `thenAccept(x -> runTask(...)).exceptionally(...)` as an
  `exceptionally` call on the `BukkitTask`; wrapped the `runTask` in an explicit lambda block.

### Notes
- `addProgress` auto-finishes personal contracts through `QuestManager.complete`.
- Shard still omits `item_uid`; reward shards remain recipe-compatible.

---

## 2026-12-04 — Milestones 5 & 6: Beacon rituals, revive GUI + quest engine

### Implemented
- `Ritual`/`BeaconManager`: 15s self ritual (+6h), 3-Timestone revive ritual (+6h),
  10-block particle ring, 100-block warning, movement/quit/damage cancellation rules,
  offerings consumed only on completion, revive re-checks persistent ban state.
- `ReviveGui` (`InventoryHolder`): banned-player list, 6h restore on selection.
- `BeaconListener` + `/timesteal admin setbeacon` wiring.
- `Quest` base + `QuestTier`: lifecycle, dynamic listener registration/unregistration,
  progress, first-winner reward guard (`markRewarded`).
- `QuestManager`: global rotation scheduler (60m), bossbar, persistent last-quest state,
  join/quit bossbar viewer handling, personal hooks stubbed for M7.
- Five global quests: Bounty Hunter, Dragon Slayer, Mob Massacre, Nether Sprinter, Treasure Seeker.
- `QuestGui` + `QuestGuiListener` + `/quest` command (dual-tier layout, global card active).

### Build
- Milestone 5: 31 sources → **BUILD SUCCESS**.
- Milestone 6: 42 sources → **BUILD SUCCESS**.
- Error & fix: `BossBar#removeAll()` does not exist in Adventure; replaced with a
  `hideBossBar()` helper that calls `removeViewer` for each online player.

### Notes
- Global quests start immediately on enable, then rotate at the configured full interval.
- Shard PDC omits `item_uid` (see M4 note) so `ExactChoice` matching still holds.

---

## 2026-12-04 — Milestones 3 & 4: Combat/stealing + items/recipes

### Implemented
- `CombatManager`: 30s two-way tags, last-attacker lookup, projectile shooter resolution,
  anti-farm ordered-pair map (2h, preload from DB, async persist), cleanup task,
  combat-logout manual inventory drop + PvP death + broadcast.
- `CombatListener` (HIGHEST, ignoreCancelled) and `DeathListener` (HIGHEST):
  PvP steal vs environment burn. Steal math: `floor(remaining * 0.20)` clamped [1h,6h],
  then clamped to victim's remaining; killer gains only if cached; anti-farm blocks transfer.
- `PlayerConnectionListener` resolves combat logout before the quit save.
- Items:
  - `ItemKeys`, `CustomItemType`, `ItemFactory`, `ItemManager`.
  - Time Bottle (withdraw + consume), Chrono-Vial (2h transfer), Timestone, Timestone Shard.
  - PDC tags (`item_type`, `stored_seconds`, `item_uid`, `timestone`, `timestone_shard`, `crafted`),
    glint override, MiniMessage names/lore from `messages.yml`.
  - Timestone recipe registered in top/middle/bottom rows using `RecipeChoice.ExactChoice`;
    Chrono-Vial recipe (glass/amethyst/diamond).
  - `/time`, `/time withdraw`, `/time check` command + tab completion.
- Guards: anvil/grindstone/smithing prepare events null the result; inventory clicks blocked
  when a custom item would enter those stations.

### Design correction during implementation
- `ExactChoice` matches full ItemMeta, including PDC. A random per-shard `item_uid` would make
  the Timestone recipe accept only one specific shard. **Shards therefore omit `item_uid`**
  (all shards share identical PDC/name/lore), while bottles/vials/timestones keep a unique UID.
  Documented in 02_ARCHITECTURE_AND_SCHEMA.md.

### Build
- Milestone 3: 19 sources → **BUILD SUCCESS**.
- Milestone 4: 26 sources → **BUILD SUCCESS**.

### Notes
- `setEnchantmentGlintOverride(Boolean)` verified against the resolved Paper 1.21.11 API.
- `PrepareGrindstoneEvent`/`PrepareSmithingEvent` verified to exist and extend Paper's
  `PrepareResultEvent` (has `setResult`).
- Consume-before-grant enforced for bottles; withdraw deducts before item creation.

---

## 2026-12-04 — Milestone 2: Core timer, HUD & hardcore ban

### Implemented
- `TimeFormatter`: `01d 14h 22m 09s`, compact nametag form, hour/minute form, progress bar,
  color threshold helper (`green > 12h`, `yellow 2–12h`, flashing red `< 2h`).
- `HudManager`: ActionBar via MiniMessage + per-player scoreboard team prefix (main scoreboard).
- `TimeManager`:
  - `ConcurrentHashMap` cache retained across sessions; `AtomicLong` timer in `PlayerTimeData`.
  - Async 1s decrement; main 1s HUD refresh; async 5m batch save.
  - Pre-login DB load with 10s timeout (fail closed), banned gate, offline drain
    (`floor(elapsedSeconds * 0.25)`, capped at 7 days, `last_seen <= 0` skipped).
  - One-shot elimination guard (`AtomicBoolean`), lightning effect, global thunder,
    broadcast, DB ban, custom kick.
  - Shutdown sync flush of every cached row.
- `PlayerConnectionListener`: `AsyncPlayerPreLoginEvent` ban gate with Component kick,
  join HUD/drain, quit save.

### Build
- `mvn clean package` → **BUILD SUCCESS** (16 sources).
- No compile errors.

### Decisions / notes
- Async tick only mutates `PlayerTimeData`; elimination/HUD are marshalled to main via `runTask`.
- Pre-login DB read blocks the pre-login thread up to 10s — acceptable because the event is async,
  and fail-closed avoids letting a banned player in during a DB outage.
- `HudManager` assigns the main scoreboard to the player for reliable team prefix rendering.
  Revisit if another scoreboard plugin is introduced.
- Offline-drain zero sets `is_banned` and broadcasts from a scheduled main task.

---

## 2026-12-04 — Milestone 1: Project setup, config & storage

### Implemented
- `pom.xml` with Paper `1.21.11-R0.1-SNAPSHOT` (provided), HikariCP 6.2.1, sqlite-jdbc 3.47.1.0,
  mysql-connector-j 9.1.0, shade plugin 3.6.0, compiler release 21.
- `plugin.yml` with `/time`, `/quest`, `/timesteal`, permission tree, aliases.
- Full `config.yml`, `messages.yml` (MiniMessage), `schema.sql`.
- `ConfigManager` (validated typed access, beacon mutators), `Messages` (safe placeholders).
- `Storage` SPI + `AbstractSqlStorage` (HikariCP, DDL, player/ban/cooldown/quest/state CRUD,
  transactional batch save, sync shutdown flush) + SQLite/MySQL dialects + factory.
- Models: `PlayerTimeData` (thread-safe `AtomicLong` timer + one-shot elimination guard),
  `BannedPlayer`, `PersonalQuestData`, `DeathCause`.
- Plugin entrypoint wires config/messages/storage and fails fast on storage init errors.

### Build
- Command: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home mvn -B clean package`
- Result: **BUILD SUCCESS** (1m49s). Jar: `target/TimestealSMP-1.0.0.jar` (shaded).
- Warnings: overlapping `META-INF/services/java.sql.Driver` between sqlite/mysql; shade keeps one.
  Both drivers are loaded via explicit `HikariConfig#setDriverClassName`, so this is harmless.
  Overlapping `MANIFEST.MF`/module-info filtered except service file. Revisit if MySQL driver
  fails to load at runtime.
- Shaded `slf4j-api` is included (Hikari dependency). Harmless but may be excluded later.

### Decisions / notes
- SQLite pool size fixed at 1 to serialize writes (WAL + busy_timeout 5000).
- Portable SQL: update-then-insert for rare rows; dialect-specific upsert only for players.
- `created_at` is set on first insert and preserved by both upsert dialects.
- `banned_at` intentionally not added; `last_seen` at elimination doubles as ban time for the GUI.

---

## 2026-12-04 — Milestone 0: Context initialisation

### Environment discovered
- Workspace: `/Users/prathamsingh` (home; no existing project).
- Project created at `/Users/prathamsingh/Development/Projects/TimestealSMP`.
- Maven **3.9.16**; default `mvn` runs on JDK 26, but Temurin **JDK 21.0.9** is installed at
  `/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home`.
  → All builds explicitly set `JAVA_HOME` to the JDK 21 home.
- PaperMC repo reachable (HTTP 200).
- Gradle is not installed → **Maven** chosen.

### Decisions
| # | Decision | Rationale |
|---|---|---|
| D-001 | Paper API **1.21.11-R0.1-SNAPSHOT** | Latest stable 1.21.x line in the repo at build time; Java 21 compatible. |
| D-002 | Java **21** via `<maven.compiler.release>21</maven.compiler.release>` | Matches server runtime requirement; avoids JDK 26 bytecode. |
| D-003 | **Maven** + `maven-shade-plugin` | Gradle absent; shade produces a single drop-in jar with HikariCP/SQLite/MySQL. |
| D-004 | **HikariCP 6.2.1**, **sqlite-jdbc 3.47.1.0**, **mysql-connector-j 9.1.0** | Stable, Java 21 compatible. Versions may be bumped if resolution fails. |
| D-005 | Single plugin jar, **no relocation** | Hikari/sqlite/mysql are not present on Paper's classpath; shading is required. Minimise dependency footprint. |
| D-006 | Storage SPI + SQLite/MySQL backends | Spec requires both; shared `AbstractSqlStorage` avoids duplication. |
| D-007 | Timer arithmetic async, all Bukkit API main-thread | Hard rule from Part 2.3; async ticks only touch `AtomicLong` cache and schedule main work. |
| D-008 | Cache retains `PlayerTimeData` after quit | Avoids rejoin race and duplicate loads; offline drain uses `last_seen`. Bounded by unique players. |
| D-009 | Ban gate at `AsyncPlayerPreLoginEvent` | Prevents banned players from loading into the world; DB load naturally async. |
| D-010 | Combat-logout handled manually in quit listener | Player is leaving; manually drop inventory + apply PvP steal + elimination rather than rely on a death event. |
| D-011 | Scoreboard **teams** for nametag time | Required by spec; team prefix carries colored MiniMessage time. (Vanilla below-name objective only supports numeric scores.) |
| D-012 | Dynamic quest listeners | Each active quest is a `Listener` registered on activation and removed with `HandlerList.unregisterAll` on completion/expiry/quit. |
| D-013 | Personal contracts: one row per UUID | Spec implies one active contract per player; re-assignment resets the 240m window. |
| D-014 | Timestone recipe registered in 3 row positions | Shaped recipes are position-sensitive; improves UX without ambiguity. |
| D-015 | Anti-exploit guards on anvil/grindstone/smithing | PDC survives normal meta copies; these stations are the main rename/dupe vectors. |

### Planned dependency coordinates
```xml
io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT (provided)
com.zaxxer:HikariCP:6.2.1
org.xerial:sqlite-jdbc:3.47.1.0
com.mysql:mysql-connector-j:9.1.0
```
Build plugins: `maven-compiler-plugin:3.13.0`, `maven-shade-plugin:3.6.0`.

### Notes
- `.context/` protocol created before any Java source, per instructions.
- Milestone 1 (project setup + storage) marked IN PROGRESS.

---

## Template for future entries

```
## YYYY-MM-DD — Milestone N: <title>
### Implemented
- ...
### Build
- Command: ...
- Result: BUILD SUCCESS / failure
- Errors & fixes: ...
### Decisions
- ...
### Follow-ups
- ...
```
