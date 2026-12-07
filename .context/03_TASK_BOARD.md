# 03 — TASK BOARD (Live Kanban)

**Rule:** exactly one `[IN PROGRESS]` task at a time. Every milestone ends with:
1. move it to `## [DONE]`,
2. update `00_PROJECT_INDEX.md`,
3. append build/verification notes to `05_DEVLOG_AND_DECISIONS.md`,
4. run `mvn clean package`.

---

## [IN PROGRESS]

_None — all milestones complete._

---

## [DONE]

- [x] **Repository reload + open-source license (2026-12-05)**
  - [x] Re-cloned `git@github.com:DevPratham404/TimeSteal.git` and adopted it as the working project
  - [x] Incorporated upstream MySQL SSL config and JUnit 5 test suite
  - [x] Added MIT `LICENSE`
  - [x] Added `CONTRIBUTING.md`, `CHANGELOG.md`, and GitHub Actions build workflow
  - [x] Added README badges + license section and Maven license/SCM metadata
  - [x] Build: `mvn clean package` → BUILD SUCCESS (tests pass)

- [x] **UX polish + GitHub README (2026-12-05)**
  - [x] `/time` tip line, `/time help` clickable command list, `help` tab completion
  - [x] Join tip with clickable `/quest` and `/time`
  - [x] Quest GUI: your-time card, close button, refresh button, UI sounds
  - [x] Revive GUI: close button and selection/open sounds
  - [x] Ritual start/completion Adventure titles
  - [x] `Messages` falls back to bundled keys so old `messages.yml` files still receive new strings
  - [x] Added `README.md` and `.gitignore`
  - [x] Build: `mvn clean package` → BUILD SUCCESS

- [x] **Feature — Magical beacon ritual animation (2026-12-05)**
  - [x] Vanilla-only particles: `DUST` / `DUST_COLOR_TRANSITION`, `END_ROD`, `ENCHANT`, `FIREWORK`, `TOTEM_OF_UNDYING`, `SOUL_FIRE_FLAME`
  - [x] SELF palette gold/aqua; REVIVE palette violet/rose
  - [x] Start burst, counter-rotating arcs, double helix, beam, shockwave pulses
  - [x] `celebrate(...)` finale: triple ground rings, light pillar, firework/totem burst, layered sounds
  - [x] Idle aura when no ritual runs, gated by `beacon.idle-particles` (default `true`)
  - [x] Build: `mvn clean package` → BUILD SUCCESS

- [x] **Hotfix — Block custom items in vanilla crafting / Beacon creation (2026-12-05)**
  - [x] `PrepareItemCraftEvent` guard clears results when any custom PDC item is in the matrix
  - [x] Plugin recipes still allowed (3 shards → Timestone; Chrono-Vial)
  - [x] Prevents Timestone (Nether Star) from being crafted into a Beacon
  - [x] Build: `mvn clean package` → BUILD SUCCESS

- [x] **Hotfix — MiniMessage placeholder rendering (2026-12-05)**
  - [x] Audited every chat/ActionBar/GUI message call and placeholder source
  - [x] `Messages#parse` now rewrites `{key}` → `<key>` and binds values with `Placeholder.unparsed`
  - [x] Added `Messages#parseParsed`/`componentParsed` for trusted internal MiniMessage (HUD color)
  - [x] Added unresolved-placeholder safety net (strip + warning, no raw `{...}` shown)
  - [x] HUD ActionBar/nametag no longer bypass the message renderer
  - [x] Build: `mvn clean package` → BUILD SUCCESS

- [x] **Milestone 0 — Markdown Context Protocol**
  - [x] Created `.context/` with all 6 files, fully populated
  - [x] Recorded architecture, schema, mechanics, config/commands, task plan, devlog
  - [x] Verified Java 21 + Maven + PaperMC repository availability

- [x] **Milestone 1 — Project Setup, Config & Storage**
  - [x] `pom.xml` (Java 21, Paper 1.21.11, shade, HikariCP, SQLite, MySQL)
  - [x] `plugin.yml` (main, api-version, commands, permissions) + full resources
  - [x] `ConfigManager` + full `config.yml`
  - [x] `Messages` + full `messages.yml`
  - [x] `Storage` SPI, `AbstractSqlStorage` (DDL + CRUD), SQLite/MySQL backends, factory
  - [x] Data models (`PlayerTimeData`, `BannedPlayer`, `PersonalQuestData`, `DeathCause`)
  - [x] `TimeStealSMPPlugin` skeleton wiring
  - [x] Build: `mvn clean package` → BUILD SUCCESS (2026-12-04)

- [x] **Milestone 2 — Core Timer, HUD & Hardcore Ban**
  - [x] `TimeFormatter` + thresholds/flash + progress bar helpers
  - [x] `TimeManager`: cache, async 1s tick, online set, 5m batch save, quit/disable flush
  - [x] Offline drain (25%, 7d cap, missing `last_seen` safety, offline zero-out ban)
  - [x] `HudManager`: ActionBar + scoreboard-team nametag prefix
  - [x] Elimination: lightning effect, global thunder, broadcast, persistent ban, custom kick
  - [x] `PlayerConnectionListener`: async ban gate, join drain, quit save
  - [x] Build: `mvn clean package` → BUILD SUCCESS (2026-12-04)

- [x] **Milestone 3 — Combat, PvP Stealing & Deaths**
  - [x] `CombatManager`: 30s tags, last attacker, projectile owner resolution
  - [x] 20% steal clamp [1h,6h], anti-farm 2h per ordered pair, preload + persistence
  - [x] Environment burn 2h
  - [x] Combat logout: manual drops, steal, elimination
  - [x] `CombatListener` + `DeathListener`, quit ordering
  - [x] Build: `mvn clean package` → BUILD SUCCESS (2026-12-04)

- [x] **Milestone 4 — Custom Items, Recipes & Guards**
  - [x] `ItemKeys`, `CustomItemType`, `ItemFactory` (PDC, glint, lore, UID policy)
  - [x] `/time withdraw` + bottle consumption (deduct-first)
  - [x] Chrono-vial 2h transfer to another player
  - [x] Timestone Shard → Timestone shaped recipe (3 row positions, ExactChoice)
  - [x] Anvil/grindstone/smithing exploit guards
  - [x] `ItemListener`, `InventoryGuardListener`, `/time` command
  - [x] Build: `mvn clean package` → BUILD SUCCESS (2026-12-04)

- [x] **Milestone 5 — Beacon Rituals & Revive GUI**
  - [x] Beacon location set/save/validate
  - [x] 15s self ritual: ring particles, 100-block warning, cancel rules, +6h
  - [x] 3-Timestone revive ritual + banned-player GUI + 6h restore
  - [x] `BeaconManager`, `Ritual`, `ReviveGui`, `BeaconListener`
  - [x] Build: `mvn clean package` → BUILD SUCCESS (31 sources, 2026-12-04)

- [x] **Milestone 6 — Quest Engine + Hourly Global Quests**
  - [x] `Quest` abstraction with dynamic listener registration + chat broadcasts
  - [x] Rotation scheduler (60 min), first-winner logic, reward Timestone
  - [x] 5 global quests (Bounty Hunter, Dragon Slayer, Mob Massacre, Nether Sprinter, Treasure Seeker)
  - [x] `/quest` GUI global section
  - [x] Build: `mvn clean package` → BUILD SUCCESS (42 sources, 2026-12-04)
  - [x] Removed the global-quest BossBar (space-heavy) in favour of chat announcements

- [x] **Milestone 7 — Personal 4-Hour Contracts**
  - [x] Persistence + 240m assignment sweep + rejoin reactivation
  - [x] 6 contracts (Crossbow Marksman, Villager Tycoon, Enderman Hunter, Master Brewer, Deep Diver, Nether Strider)
  - [x] Rewards: Timestone Shard + 1h; progress bars in GUI
  - [x] Build: `mvn clean package` → BUILD SUCCESS (49 sources, 2026-12-04)
  - [x] Fix: `savePersonalQuest` now upserts quest_id/assigned_at/expires_at/target on reassignment

- [x] **Milestone 8 — Commands, Tab Completion, Permissions & Final QA**
  - [x] `/time`, `/time withdraw`, `/time check`; `/quest`; `/timesteal admin …`
  - [x] Tab completers: time subcommands/players/hours; admin subcommands/worlds/players/items/amounts
  - [x] Permission gates align with `plugin.yml` (`use`, `withdraw`, `items.use`, `quest`, `beacon.use`, `admin`)
  - [x] Verified 75 message keys and 47 config keys referenced by Java all exist
  - [x] Reconciled `00_PROJECT_INDEX.md` (removed unused util/quests.yml, added personal base + QuestGuiListener + DeathCause)
  - [x] Final `mvn clean package` → BUILD SUCCESS; jar contains plugin.yml + all classes (49 sources)
