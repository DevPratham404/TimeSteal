# 04 — CONFIG, COMMANDS, PERMISSIONS & MESSAGES

This is the operator/player reference. Shipped defaults must match this file.

---

## 1. `config.yml` (full default)

```yaml
# ─────────────────────────────────────────────────────────────
# TimestealSMP
# All durations are in seconds unless the key says otherwise.
# ─────────────────────────────────────────────────────────────

starting-time-seconds: 86400          # 24h for new players
save-interval-seconds: 300            # batch DB save every 5 min
offline-drain-multiplier: 0.25        # offline players lose 25% speed
offline-drain-max-hours: 168          # cap elapsed offline time at 7 days

storage:
  type: sqlite                        # sqlite | mysql
  mysql:
    host: localhost
    port: 3306
    database: timesteal
    username: root
    password: ""
    pool-size: 10

hud:
  actionbar-enabled: true
  nametag-enabled: true
  flash-under-seconds: 7200           # < 2h flashes red
  yellow-under-seconds: 43200         # <= 12h yellow; above green

combat:
  tag-seconds: 30
  steal-percent: 0.20                 # 20%
  min-steal-seconds: 3600             # 1h
  max-steal-seconds: 21600            # 6h
  anti-farm-hours: 2

death:
  environment-penalty-seconds: 7200   # 2h burned on non-PvP death

elimination:
  lightning-effect: true
  global-sound: true

items:
  time-bottle:
    min-withdraw-hours: 1
    min-remaining-seconds: 3600       # must leave at least 1h after withdrawing
    glow: false
  chrono-vial:
    transfer-seconds: 7200            # 2h per use
    glow: true
  timestone:
    glow: true
  timestone-shard:
    glow: true

beacon:
  world: ""                            # set by /timesteal admin setbeacon
  x: 0
  y: 0
  z: 0
  ritual-seconds: 15
  radius: 10.0
  warn-radius: 100.0
  self-boost-seconds: 21600            # +6h
  revive-time-seconds: 21600           # revived player starts at 6h
  particle-interval-ticks: 5
  idle-particles: true                 # subtle aura while no ritual is running

quests:
  global:
    enabled: true
    interval-minutes: 60
    reward: timestone
  personal:
    enabled: true
    interval-minutes: 240
    reward-shard: true
    reward-seconds: 3600               # +1h
    check-interval-seconds: 60

messages:
  prefix: "<gradient:#00d4ff:#7b2ff7><bold>⌛ Timesteal</bold></gradient> <dark_gray>»</dark_gray> "
```

Config accessor methods in `ConfigManager` validate and clamp values; invalid values log a warning and
fall back to defaults.

---

## 2. `messages.yml` (MiniMessage keys)

Shipped keys (all support MiniMessage; `{prefix}` is prepended automatically for chat messages):

```yaml
prefix: "<gradient:#00d4ff:#7b2ff7><bold>⌛ Timesteal</bold></gradient> <dark_gray>»</dark_gray> "

general:
  no-permission: "<red>You don't have permission to do that."
  player-only: "<red>Only players can use this command."
  unknown-player: "<red>Unknown player: <white>{player}</white>."
  invalid-number: "<red>Invalid number: <white>{input}</white>."
  reloaded: "<green>Configuration and messages reloaded."

time:
  balance: "<gray>You have <white>{time}</white> remaining."
  other-balance: "<gray>{player} has <white>{time}</white> remaining."
  withdrew: "<green>Withdrew <white>{time}</white> into a Time Bottle."
  withdraw-min: "<red>You must withdraw at least <white>{hours}h</white>."
  withdraw-too-much: "<red>Not enough time. You can withdraw at most <white>{max}h</white>."
  withdraw-reserve: "<red>You must keep at least <white>{time}</white> after withdrawing."
  bottle-used: "<green>Opened a Time Bottle: <white>+{time}</white>."
  bottle-invalid: "<red>That Time Bottle is empty or invalid."
  vial-used: "<green>Transferred <white>{time}</white> to <white>{player}</white>."
  vial-received: "<green>{player} gave you <white>{time}</white>."
  vial-self: "<red>You can't use a Chrono-Vial on yourself."
  vial-insufficient: "<red>You need more than <white>{time}</white> to use this vial."

hud:
  actionbar: "<gray>⏳ {color}{time}"
  nametag: "<gray>{time}"

combat:
  tagged: "<red>⚔ Combat tagged for {seconds}s — logging out will kill you!"
  tag-ended: "<green>Combat tag expired."
  steal: "<green>⚔ You stole <white>{time}</white> from <white>{victim}</white>."
  stolen-from: "<red>☠ <white>{killer}</white> stole <white>{time}</white> from you."
  no-steal-cooldown: "<gray>Anti-farm: no time stolen from {victim} (2h cooldown)."
  combat-logout: "<red>☠ {player} combat-logged and dropped their time!"
  killer-offline: "<gray>Your victim's time could not be transferred (you are offline)."

death:
  environment: "<red>☠ You died and burned <white>{time}</white> into the void."
  pvp-killed: "<red>☠ You were killed by <white>{killer}</white>."
  eliminated-broadcast: "<dark_red><bold>☠ ELIMINATED</bold></dark_red> <gray>» <white>{player}</white> ran out of time ({cause})."
  eliminated-kick: "<dark_red><bold>YOU RAN OUT OF TIME</bold></dark_red>\n\n<gray>Your {hours}-hour life has ended.\n<gray>The hardcore ban is permanent unless revived at the Spawn Time Beacon.\n\n<dark_gray>Cause: {cause}"
  banned-kick: "<dark_red><bold>TIME BANNED</bold></dark_red>\n\n<gray>You have no time left.\n<gray>Ask the server owner about a Revive Ritual.\n\n<dark_gray>Reason: {reason}"

beacon:
  not-set: "<red>The Spawn Time Beacon has not been set. Ask an admin."
  invalid-block: "<red>The configured beacon block no longer exists."
  need-timestone: "<red>You need a Timestone to offer."
  need-three: "<red>You need <white>3 Timestones</white> to start a revive ritual."
  ritual-start-self: "<green>Ritual started! Stay within <white>{radius}</white> blocks for <white>{seconds}s</white>."
  ritual-start-revive: "<green>Revive ritual started for <white>{player}</white>! Stay close for <white>{seconds}s</white>."
  ritual-progress: "<gradient:#00d4ff:#7b2ff7>Ritual</gradient> <gray>{bar} <white>{percent}%</white> <dark_gray>({seconds}s)"
  ritual-warning: "<gold>⚡ A time ritual is being performed nearby. Defend or disrupt it!"
  ritual-cancelled-move: "<red>Ritual cancelled — you left the ritual ring."
  ritual-cancelled-damage: "<red>Ritual cancelled — you took damage."
  ritual-cancelled-death: "<red>Ritual cancelled — you died."
  ritual-cancelled-missing: "<red>Ritual cancelled — you no longer hold the required Timestones."
  ritual-complete-self: "<green>✦ Ritual complete! <white>+{time}</white> added to your timer."
  ritual-complete-revive: "<green>✦ <white>{player}</white> has been revived with <white>{time}</white>."
  ritual-broadcast-self: "<light_purple>✦ <white>{player}</white> completed a time ritual at the beacon."
  ritual-broadcast-revive: "<light_purple>✦ <white>{player}</white> revived <white>{target}</white> at the beacon!"
  revive-title: "<dark_red><bold>Select a player to revive</bold></dark_red>"
  revive-empty: "<gray>No banned players to revive."
  revive-head-lore:
    - "<gray>Banned: <white>{date}</white>"
    - "<gray>Reason: <white>{reason}</white>"
    - ""
    - "<yellow>Click to start a 15s revive ritual"
  revive-unavailable: "<red>That player is no longer banned."

quests:
  global-started: "<gradient:#00d4ff:#7b2ff7><bold>GLOBAL QUEST</bold></gradient> <gray>» <white>{name}</white>\n<gray>{description}\n<yellow>First to complete wins <white>1 Timestone</white>!"
  global-completed: "<gradient:#ffd700:#ff8c00><bold>QUEST COMPLETE</bold></gradient> <gray>» <white>{player}</white> won <white>{name}</white> and a <white>Timestone</white>!"
  global-ended: "<gray>The global quest <white>{name}</white> ended without a winner."
  personal-assigned: "<gradient:#00d4ff:#7b2ff7><bold>NEW CONTRACT</bold></gradient> <gray>» <white>{name}</white>\n<gray>{description} <dark_gray>({minutes}m)"
  personal-completed: "<green>✦ Contract complete: <white>{name}</white>! <gray>Reward: <white>1 Timestone Shard</white> + <white>1h</white>."
  personal-expired: "<gray>Your contract <white>{name}</white> expired. A new one will be assigned."
  progress: "<gray>{name}: <white>{progress}/{target}</white> <dark_gray>{bar}"
  none: "<gray>No active quest."

gui:
  quest-title: "<dark_gray>Timesteal <gray>» <white>Quests"
  global-item: "<gradient:#00d4ff:#7b2ff7><bold>Global Quest</bold></gradient>"
  personal-item: "<gradient:#ffd700:#ff8c00><bold>Personal Contract</bold></gradient>"
  refresh: "<green>Refresh"
  time-left: "<gray>Time left: <white>{time}</white>"
  reward-global: "<gray>Reward: <white>1 Timestone</white>"
  reward-personal: "<gray>Reward: <white>1 Timestone Shard</white> + <white>1h</white>"
  inactive: "<dark_gray>No active quest"

admin:
  setbeacon: "<green>Spawn Time Beacon set at <white>{x}, {y}, {z}</white> in <white>{world}</white>."
  setbeacon-look: "<red>Look at a Beacon block within 10 blocks, or provide coordinates."
  unban: "<green>Unbanned <white>{player}</white> and set their time to <white>{time}</white>."
  settime: "<green>Set <white>{player}</white>'s time to <white>{time}</white>."
  give: "<green>Gave <white>{amount}x {item}</white> to <white>{player}</white>."
  unknown-item: "<red>Unknown item. Use: time_bottle, chrono_vial, timestone, timestone_shard."
  usage: "<gray>/timesteal admin <setbeacon|unban|settime|give|reload>"
```

Placeholder policy: templates use `{player}`, `{time}`, `{hours}`, `{max}`, `{seconds}`, `{percent}`,
`{bar}`, `{radius}`, `{item}`, `{amount}`, `{date}`, `{reason}`, `{cause}`, `{name}`, `{description}`,
`{progress}`, `{target}`, `{minutes}`, `{world}`, `{x}`, `{y}`, `{z}`, `{killer}`, `{victim}`,
`{color}`, `{uid}`. `Messages#parse` rewrites each supplied `{key}` to a `<key>` tag and binds it with
`Placeholder.unparsed`, so player names cannot inject MiniMessage. The HUD uses `Messages#componentParsed`
with `Placeholder.parsed` for its internal color tag. Any unsupplied `{token}` is stripped and logged as a
warning by the central renderer rather than being shown literally.

---

## 3. Commands

### 3.1 `/time`
| Usage | Permission | Description |
|---|---|---|
| `/time` | `timesteal.use` | Show your remaining time plus a clickable tip. |
| `/time help` | `timesteal.use` | Show clickable command help. |
| `/time withdraw <hours>` | `timesteal.withdraw` | Convert whole hours into a Time Bottle (min 1h; must retain configured reserve). |
| `/time check <player>` | `timesteal.admin` | View another player's time (works offline via cache/DB). |

Aliases: `/timer`, `/tt` (configurable via plugin.yml aliases).
Tab-completion:
- Arg 1: `help`, `withdraw`, `check` (filtered by permission).
- Arg 2 for `check`: online player names.
- Arg 2 for `withdraw`: `1`, `2`, `4`, `6`, `12`, `24` suggestions.

### 3.2 `/quest`
| Usage | Permission | Description |
|---|---|---|
| `/quest` | `timesteal.quest` | Open the dual-tier quest GUI (global + personal contract). |

Tab-completion: none.
GUI:
- Global card (slot 4), personal card (slot 22), your-time card (slot 40).
- Close (slot 45) and refresh (slot 49); filler everywhere else.
- Progress bar 10 segments, percent, time remaining, reward line.
- Clicking close/refresh plays a UI sound; all other clicks cancelled.

### 3.3 `/timesteal`
| Usage | Permission | Description |
|---|---|---|
| `/timesteal` | `timesteal.admin` | Show admin help. |
| `/timesteal admin setbeacon` | `timesteal.admin` | Set beacon to the block you are looking at (≤10 blocks, must be BEACON). |
| `/timesteal admin setbeacon <world> <x> <y> <z>` | `timesteal.admin` | Set beacon explicitly (block must be BEACON). |
| `/timesteal admin unban <player>` | `timesteal.admin` | Clear ban and set 6h. |
| `/timesteal admin settime <player> <hours>` | `timesteal.admin` | Set a player's timer (supports decimals, min 0). |
| `/timesteal admin give <player> <item> [amount]` | `timesteal.admin` | Give a PDC item. |
| `/timesteal admin reload` | `timesteal.admin` | Reload config + messages (does not restart timers). |

Tab-completion:
- Arg 1: `admin`.
- Arg 2: `setbeacon`, `unban`, `settime`, `give`, `reload`.
- Arg 3+: world names / online players / item ids / amount.

### 3.4 Permission tree
| Node | Default | Grants |
|---|---|---|
| `timesteal.use` | true | `/time` balance, HUD. |
| `timesteal.withdraw` | true | `/time withdraw`. |
| `timesteal.items.use` | true | Use bottles/vials. |
| `timesteal.quest` | true | `/quest`. |
| `timesteal.beacon.use` | true | Offer Timestones at the beacon. |
| `timesteal.admin` | op | All `/timesteal admin` + `/time check`. |
| `timesteal.*` | op | Wildcard. |

---

## 4. Player-facing rules summary (for `/time` help / docs)

- You start with **24 hours** of life. It ticks down every second.
- Offline, you lose time at **25%** speed (capped at 7 days of drain).
- At **0**, you are **hardcore banned** until revived.
- Kill a player in PvP to steal **20%** of their time (1h–6h), once per pair every **2h**.
- Non-PvP deaths burn **2 hours**.
- **Combat log** = death; 30-second tag.
- Withdraw time into **Time Bottles**; transfer with **Chrono-Vials**; offer **Timestones** at the beacon
  for **+6h** or a **revive**.
- Complete the hourly **Global Quest** or your 4-hour **Personal Contract** for rewards.
