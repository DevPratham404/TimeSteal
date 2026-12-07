# 01 — GAME DESIGN & MECHANICS (Source of Truth)

All values below are defaults; every tunable is exposed in `config.yml` (see `04_CONFIG_AND_COMMANDS.md`).
Seconds are the canonical internal unit; hours are display/UX sugar.

---

## 1. Core time economy

### 1.1 Starting time
- New player `time_seconds = 86_400` (24h).
- Created on first join (pre-login load returns null → new row inserted).
- Maximum time is unbounded (long), but individual operations clamp to `Long.MAX_VALUE` safety margin.

### 1.2 Live tick
- A repeating scheduler task runs every **20 ticks (1 second)**.
- For every online player: `time_seconds -= 1`.
- Tick work is split:
  - **Async task:** arithmetic on thread-safe in-memory rows (`AtomicLong`), snapshot of players at zero.
  - **Main task (scheduled per tick):** ActionBar/nametag refresh, elimination effects, kicks.
- Batch SQLite/MySQL save every **5 minutes** (`save-interval-seconds: 300`).
- Immediate saves: `PlayerQuitEvent`, elimination, PvP steal, withdraw/consume, plugin disable (sync flush).
- If `time_seconds <= 0` → clamp to `0` and trigger elimination exactly once (`AtomicBoolean eliminated`).

### 1.3 HUD
Format: `01d 14h 22m 09s` (days always 2 digits minimum; hours 2; minutes 2; seconds 2).
- ActionBar via MiniMessage:
  - `remaining > 12h` → green (`<green>`).
  - `2h <= remaining <= 12h` → yellow (`<yellow>`).
  - `remaining < 2h` → flashing red: alternates `<red>` / `<dark_red>` each second.
- Nametags: scoreboard team per player; team prefix holds the colored, compact time (`<gray>01d 14h</gray> `).
  - Prefix length constrained by Minecraft (64 legacy chars); component is kept < 40 visible chars.
  - Team name `ts_<first 12 hex chars of UUID>`.
  - Updated once per second on main thread.
- HUD is suppressed for banned/eliminated players.

### 1.4 Offline drain
- Offline players lose time at **25%** of real elapsed time.
- Computed on login: `drain = floor((now - last_seen) / 1000 * 0.25)`.
- `elapsed` is capped at `offline-drain-max-hours` (default **168h / 7d**) to avoid catastrophic zeroing after long absences.
- If `last_seen <= 0`, or `elapsed <= 0`, no drain (graceful missing/corrupt timestamp).
- If `time - drain <= 0`: set to `0`, mark banned, persist, kick with ban screen. No death event.
- If the account is already banned: deny at pre-login before any drain.
- `last_seen` is updated on every save while online, on quit, and on elimination.

### 1.5 Zero-time elimination (hardcore ban)
Triggered when timer reaches 0 (tick, PvP steal, environment burn, combat logout, offline drain).
Sequence (main thread):
1. `World#strikeLightningEffect(player.getLocation())` (visual only, no fire).
2. Global thunder sound + wither/ender-dragon cue.
3. Broadcast MiniMessage elimination (player, cause).
4. `is_banned = true`, `ban_reason`, `last_seen = now` in DB (async upsert).
5. Kick with custom MiniMessage ban screen.
6. Player cannot rejoin; only a Revive Ritual (or admin unban) clears the flag.

### 1.6 Death causes
| Cause | Effect |
|---|---|
| PvP kill (player killer) | Steal 20% of victim's remaining, clamped [1h, 6h], anti-farm checked. Victim loses exactly the stolen amount. Killer gains it. |
| Environment / mob death | Victim burns **2h** (`7200s`) into the void (floor at 0). |
| Combat logout | Treated as PvP death by last attacker: inventory dropped at logout location, steal applied if anti-farm allows, victim eliminated if 0. |
| Offline drain to 0 | Elimination (no death drops). |
| Zero from self-withdraw | Prevented (see §3.1) so a player cannot withdraw themselves to death. |

### 1.7 PvP steal math
```
victimTime = victim.seconds
rawSteal  = floor(victimTime * 0.20)
steal     = clamp(rawSteal, 3600, 21600)
if steal > victimTime: steal = victimTime      // floor at 0, no negative
victim -= steal
killer += steal
```
- Anti-farm cooldown: **2 hours (7,200,000 ms)** per ordered `(killerUUID, victimUUID)` pair.
- Cooldown is consumed/set only when a steal actually happens (or on any PvP kill? **decision:** set on any PvP kill, even if steal clamped to 0 by victim already at 0, to prevent spam; record `last_steal`).
- If cooldown is active: no transfer, but victim still dies normally; killer receives a "no time stolen (cooldown)" message.
- Killer and victim get action-bar/chat feedback.

### 1.8 Combat tag
- Tag duration **30 seconds**.
- Applied on `EntityDamageByEntityEvent` player→player (direct or projectile; resolve shooter).
- Tag is applied to **both** attacker and victim.
- Tag refreshes on each hit.
- On quit while tagged: manual PvP-death handling (drop inventory, steal, eliminate if 0), broadcast.
- Tag cleared on death (after handling), quit (after handling), and after expiry.

---

## 2. Custom physical time items (PDC contract)

All items:
- Identified **exclusively** by `PersistentDataContainer` under namespace `timestealsmp` (Paper `NamespacedKey(plugin, ...)`).
- Carry a unique `item_uid` (UUID string) for audit/traceability.
- Have MiniMessage display names and lore; lore alone is never trusted.
- Cannot be renamed in an anvil; anvil/grindstone/smithing use of custom items is blocked.

| Key | Type | Meaning |
|---|---|---|
| `timestealsmp:item_type` | STRING | `time_bottle`, `chrono_vial`, `timestone`, `timestone_shard`. |
| `timestealsmp:stored_seconds` | LONG | Time stored in a Time Bottle (> 0). |
| `timestealsmp:item_uid` | STRING | Unique item UUID. |
| `timestealsmp:timestone` | BYTE (1) | Explicit spec tag on Nether Star. |
| `timestealsmp:timestone_shard` | BYTE (1) | Explicit spec tag on Amethyst Shard. |
| `timestealsmp:crafted` | BYTE (1) | Marks plugin-crafted origin (recipes / rewards). |

### 2.1 Time Bottle
- Command: `/time withdraw <hours>` (integer, min 1).
- Material: `GLASS_BOTTLE`, amount 1, PDC `stored_seconds = hours * 3600`.
- Withdraw rules:
  - Must have `timesteal.withdraw`.
  - Hours ≥ 1 and ≤ `floor(remaining / 3600)`.
  - Withdrawal must leave at least `items.time-bottle.min-remaining-seconds` (default **3600s**) — prevents self-elimination and cheap suicides.
  - Deducts immediately, saves async, bottle goes to inventory (drop at feet if full).
- Right-click (air/block): consumes 1 bottle, adds `stored_seconds` back, message with amount. Invalid/0 bottles are rejected and destroyed with a warning.

### 2.2 Chrono-Vial
- Material: `HONEY_BOTTLE`, amount 1, PDC `item_type=chrono_vial`.
- Craftable recipe: see §3.
- Right-click **another player**:
  - User must have > 2h remaining (after transfer must be ≥ 1s).
  - Transfers exactly **2h (7200s)** user → target.
  - Consumes 1 vial.
  - Cannot target self; requires `timesteal.items.use`.
  - Cancelled if either party is banned/eliminated mid-action.
- Right-click air/block: cancelled with a helpful action-bar message (not consumed).

### 2.3 Timestone
- Material: `NETHER_STAR`, amount 1.
- PDC `timestone=1` + `item_type=timestone`.
- Glint via `ItemMeta#setEnchantmentGlintOverride(true)`; no functional enchant.
- Lore explains beacon offering (+6h / revive).
- Uses: right-click beacon (1 → self ritual; 3 while sneaking → revive GUI). No standalone use.

### 2.4 Timestone Shard
- Material: `AMETHYST_SHARD`, amount 1.
- PDC `timestone_shard=1` + `item_type=timestone_shard`.
- Glint override + lore.
- Crafting: 3 shards (shaped, exact PDC) → 1 Timestone.
- Reward from personal contracts.

### 2.5 Recipes
**Timestone (shaped, exact PDC shards):**
```
S S S        S = Timestone Shard (ExactChoice, PDC-validated)
. . .        Result: 1 Timestone (PDC tag)
. . .
```
Actually registered as a 1-row shaped recipe:
```
[shard][shard][shard]
```
Any row position accepted by Bukkit? ShapedRecipe is position-sensitive; register three variants (top, middle, bottom rows) to be player-friendly, all producing tagged Timestone. All ingredient slots use `RecipeChoice.ExactChoice(shard)`.

**Chrono-Vial (shaped):**
```
G A G        G = Glass Bottle
G D G        A = Amethyst Shard (vanilla)
. G .        D = Diamond
             Result: 1 Chrono-Vial (PDC tag)
```
Registered as shaped recipe with exact custom result. (This consumes regular shards; Timestone Shards are PDC-distinct and will not satisfy `MaterialChoice`? ExactChoice is used for shards in the Timestone recipe; for the vial we intentionally use vanilla `MaterialChoice`.)

### 2.6 Anti-exploit rules
- `PrepareAnvilEvent`: if either input is a custom item → result null; player warned.
- `PrepareGrindstoneEvent` / `PrepareSmithingEvent`: same.
- `PrepareItemCraftEvent`: if any custom PDC item is in the crafting matrix and the
  result is not a plugin recipe, the result is cleared. This stops a Timestone
  (Nether Star material) from being crafted into a Beacon or used in any vanilla recipe.
- Custom item PDC is written **after** all meta (name/lore/glint) to survive meta copies.
- Item type is read from PDC and re-validated against expected Material; mismatches are rejected.
- `/time withdraw` produces a fresh `item_uid` every time; duplicated/stacked items with same UID are still valid (no economy duplication is possible from UID alone), but logs include it.
- Custom items are unstackable where possible (bottle/vial/timestone amount 1). Shards stack visually but the PDC UID belongs to the stack; crafting consumes the exact stack.

---

## 3. Spawn Time Beacon & rituals

### 3.1 Beacon location
- Set via `/timesteal admin setbeacon` while looking at a `BEACON` block within 10 blocks (ray trace). Alternative: `/timesteal admin setbeacon <world> <x> <y> <z>`.
- Persisted as `beacon.world`, `beacon.x/y/z` in `config.yml`.
- If missing/invalid block at runtime, interactions show an admin error; no ritual starts.

### 3.2 Self-time ritual (1 Timestone)
- Trigger: right-click beacon with ≥1 Timestone in main/off hand (not sneaking).
- Duration: **15 seconds (300 ticks)**.
- Start:
  - Consumes nothing yet.
  - Broadcast warning to players within **100 blocks**.
  - Beacon activate sound, end-rod chime; warning chat/actionbar.
- Every 5 ticks:
  - **Ritual animation** (vanilla particles only, no resource pack):
    - Two counter-rotating `DUST_COLOR_TRANSITION` arcs on the ground (gold→aqua for SELF, violet→rose for REVIVE).
    - A double helix of `DUST` rising 8–12 blocks, with `END_ROD` highlights.
    - A shimmering `END_ROD` beam and `ENCHANT` glyphs.
    - `FIREWORK` crown sparks and `SOUL_FIRE_FLAME` embers.
    - A full `DUST_COLOR_TRANSITION` shockwave pulse every ~2 seconds.
  - Progress actionbar.
  - Rising `BLOCK_AMETHYST_BLOCK_CHIME` pitch as progress increases.
- Idle aura (no active ritual): three `END_ROD` motes orbiting the beacon plus an occasional
  `DUST_COLOR_TRANSITION` pulse every ~90 ticks. Toggled by `beacon.idle-particles`.
- Cancel (no Timestone consumed) if:
  - Player moves > 10 blocks from beacon (3D distance).
  - Player takes any damage or dies.
  - Player quits, is banned, or plugin disables.
  - Beacon block is broken/no longer a beacon.
- Completion:
  - Re-validate 1 Timestone in hand; if missing → cancel.
  - Consume exactly 1 Timestone.
  - `+6h (21,600s)` to the player.
  - Lightning effect + a `celebrate(...)` finale: three expanding ground rings, a vertical light
    pillar, a `FIREWORK` / `TOTEM_OF_UNDYING` burst, and layered sounds, broadcast.

### 3.3 Revive ritual (3 Timestones)
- Trigger: **sneak + right-click** beacon while holding ≥3 Timestones.
- Opens 54-slot GUI of banned players (head = skin, name, banned-since, reason).
- Selecting a banned player closes GUI and starts a 15s ritual of type REVIVE.
- Same ring/particles/cancel rules as self ritual.
- Completion:
  - Re-validate 3 Timestones in main/off hand (total count across both).
  - Consume exactly 3.
  - Target: `is_banned = false`, `time_seconds = 21600` (6h), `ban_reason = null`, `last_seen = now`.
  - If target data not cached, update DB directly; broadcast revive.
- Edge cases:
  - Target already unbanned/online → cancel at completion, do not consume.
  - Empty banned list → GUI says "No banned players".
  - Ritual owner must stay within 10 blocks and alive.

---

## 4. Quest engine

### 4.1 Abstraction
`Quest` is an abstract `Listener` with:
- `id`, `tier`, `displayName`, `description`, `target`, `progress`, `completed`, `startedAt`, `ownerUUID` (personal) / null (global).
- `onActivate()` / `onDeactivate()` hooks; listeners registered via `PluginManager#registerEvents` **only while active** and unregistered via `HandlerList.unregisterAll(this)` on completion/expiry/quit.
- `tick(long now)` optional per-second hook (timer/position quests).
- `serializeState()` / `deserializeState(String)` for personal persistence.
- `addProgress(int)` clamps at target; when reaching target and `first` guard passes → `QuestManager` rewards + deactivates.

### 4.2 Tier 1 — Hourly Global Event Quest
- Schedule: every **60 minutes**; auto-starts; **first player to complete wins**; immediately ends.
- Broadcast: chat announcement at start and completion. No BossBar; live progress is available in `/quest`.
- At start, the next quest is chosen from the rotation (avoid immediate repeat).
- Winner: **1 Timestone** + global broadcast. Quest ends for everyone.
- If nobody completes by the next hour, it is replaced (no reward).

| # | ID | Quest | Completion condition |
|---|---|---|---|
| 1 | `bounty_hunter` | Bounty Hunter | Survive **5 continuous minutes** online with permanent Glowing. Death/quit resets that player's streak; first to reach 5m wins. |
| 2 | `dragon_slayer` | Dragon Slayer | Deal **150 damage** to the Ender Dragon (cumulative per player, first to 150). |
| 3 | `mob_massacre` | Mob Massacre | Kill **50 hostile mobs** first. |
| 4 | `nether_sprinter` | Nether Sprinter | Reach **Y ≥ 120** in the Nether first. |
| 5 | `treasure_seeker` | Treasure Seeker | First to mine **Ancient Debris**. |

Global details:
- Glowing is applied at start and to players joining during Bounty Hunter; removed on end.
- Ender Dragon damage uses `EntityDamageByEntityEvent#getFinalDamage()` with projectile owner resolution.
- Hostile = `org.bukkit.entity.Enemy`; excludes Ender Dragon.
- Nether Y check on block change.
- Ancient Debris check on `BlockBreakEvent`.
- Quest progress is shown on demand in the `/quest` GUI; announcements are chat-only.

### 4.3 Tier 2 — Personal 4-Hour Contract
- Every **240 minutes**, each player is assigned a personal contract if they have none active.
- Persisted in `personal_quests` (one row per UUID), including progress + state string.
- `/quest` shows global + personal with progress bars.
- On completion: **1 Timestone Shard** + **+1h (3600s)** directly to timer; personal message + actionbar; new contract assigned on next 240m cycle (or immediately? **decision:** assign next contract immediately after a 5s delay, but reset the 240m timer from completion).
- On quit: listener unregistered; progress persisted. On rejoin: re-registered only if not expired/completed.
- On expiry: silently replace at next assignment sweep; progress lost.

| # | ID | Contract | Target | Notes |
|---|---|---|---|---|
| 1 | `crossbow_marksman` | Crossbow Marksman | 1 | Kill a player with a crossbow (main hand at death). |
| 2 | `villager_tycoon` | Villager Tycoon | 5 | Trade with 5 **unique** villagers (UUID set in state). |
| 3 | `enderman_hunter` | Enderman Hunter | 25 | Kill Endermen. |
| 4 | `master_brewer` | Master Brewer | 5 | Brew 5 splash potions (count resulting splash potions per brew). |
| 5 | `deep_diver` | Deep Diver | 12 | Mine Diamond Ore or Deepslate Diamond Ore. |
| 6 | `nether_strider` | Nether Strider | 2000 | Travel 2,000 blocks while in the Nether (horizontal XZ distance; block-change moves only). |

### 4.4 Quest rewards & item safety
- Global reward Timestone is dropped at the winner's location if inventory is full (never deleted).
- Personal shard + time: time added immediately; shard dropped if full.
- Rewards are guarded by a per-quest `AtomicBoolean rewarded` to prevent double-completion races (async tick + event).

### 4.5 GUI (`/quest`)
- 54 slots, dark gray glass filler.
- Slot 4: Global Quest (book/paper): name, tier, description, progress bar, time remaining, "First to finish wins".
- Slot 22: Personal Contract (writable book): name, description, progress bar, time remaining.
- Slot 40: refresh button (re-render) / clock info.
- Progress bar: `▰▰▰▰▱▱▱▱▱▱ 40%` (10 segments).
- All text MiniMessage; GUI is read-only except refresh.

---

## 5. Edge cases & invariants

- **Double elimination:** guarded by `PlayerTimeData.eliminated` (`AtomicBoolean`) and `banned`; lightning/broadcast/kick happen once.
- **Banned rejoin:** denied at `AsyncPlayerPreLoginEvent` with ban screen; no offline drain applied.
- **Timer underflow:** all subtractions clamp at 0; never negative.
- **Overflow:** additions saturate at `Long.MAX_VALUE - 1`.
- **Self-steal:** impossible (killer == victim guarded).
- **Anti-farm:** ordered pair; reversed pair (victim later kills killer) has its own cooldown.
- **Offline drain on first join:** `last_seen = 0` → no drain, starts at 24h.
- **Combat logout ordering:** combat death handling must run before normal quit save; manual inventory drop because the player is leaving.
- **Ritual + quit/death/damage:** cancel without consuming offerings.
- **Quest listener leaks:** every activation paired with `HandlerList.unregisterAll`; plugin disable unregisters all quests.
- **Item duplication:** withdraw deducts first then gives item; bottle consumption removes item first then adds time.
- **Anvil exploit:** blocked; PDC never re-derived from lore.
- **Beacon crafting exploit:** blocked; custom items cannot satisfy vanilla recipes (including Beacon), while the plugin's Timestone and Chrono-Vial recipes remain valid.
- **Server crash:** at most `save-interval` seconds of progress lost; offline drain uses periodic `last_seen`, so no double-drain.
- **Time zone/clock:** all timestamps are epoch millis (`System.currentTimeMillis()`), never wall-clock formatted for logic.
