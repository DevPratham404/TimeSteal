# ⌛ TimestealSMP

[![Build](https://github.com/DevPratham404/TimeSteal/actions/workflows/build.yml/badge.svg)](https://github.com/DevPratham404/TimeSteal/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Java 21](https://img.shields.io/badge/Java-21-orange.svg)](https://adoptium.net/)
[![Paper 1.21+](https://img.shields.io/badge/Paper-1.21%2B-blue.svg)](https://papermc.io/)

**Your life is a countdown — spend it wisely, steal it from others, and bring the fallen back.**

TimestealSMP is a PaperMC plugin that turns Minecraft survival into a hardcore time economy. Every player starts with a ticking life timer. PvP, deaths, and offline time all drain it. Hit zero and you are eliminated from the server — unless someone performs a ritual at the Spawn Time Beacon to revive you.

> Java 21 · Paper 1.21+ · SQLite or MySQL · No resource pack required

---

## ✨ Features

- **Living countdown HUD** — remaining time in the ActionBar and next to every player's nametag, with green/yellow/red urgency states.
- **PvP time stealing** — defeat another player and steal a configurable share of their remaining time, with anti-farm cooldowns.
- **Hardcore elimination** — running out of time permanently bans you until a revive ritual.
- **Spawn Time Beacon rituals** — offer Timestones to gain **+6h**, or revive a banned player with **3 Timestones**.
- **Magical vanilla animations** — a multi-layer particle ritual around the beacon using only stock particles and sounds. No resource pack, no client mods.
- **Global quests** — rotating server-wide challenges; first to finish wins a Timestone.
- **Personal contracts** — every player gets a private objective with a shard + time reward.
- **Custom time items** — Time Bottles, Chrono-Vials, Timestones, and Timestone Shards, all protected by persistent data tags.
- **Exploit guards** — custom items cannot be used in anvils, grindstones, smithing tables, or vanilla crafting recipes (including Beacons).
- **Flexible storage** — zero-config SQLite for small servers, or MySQL for networks.
- **Fully configurable messages** — every player-facing string is MiniMessage in `messages.yml`.

---

## 🎮 How it works

| Action | Effect |
|---|---|
| Join the server | Start with **24 hours** |
| Die in PvP | Lose a % of your time; your killer gains it |
| Die to the environment | Burn **2 hours** |
| Go offline | Time drains at **25%** speed (capped at 7 days) |
| Reach 0 time | Eliminated and banned |
| Complete a personal contract | **1 Timestone Shard + 1 hour** |
| Win a global quest | **1 Timestone** |

The timer is authoritative on the server. Offline drain means you cannot escape the clock by logging out.

### Time items

| Item | How to get | Use |
|---|---|---|
| **Time Bottle** | `/time withdraw <hours>` | Right-click to add stored time back |
| **Chrono-Vial** | Craft: 3 glass bottles + 1 amethyst shard | Right-click another player to transfer 2h |
| **Timestone Shard** | Personal contract reward | Craft 3 in a row to make a Timestone |
| **Timestone** | Global quest reward / 3 shards | Offer 1 at the beacon for +6h, or 3 while sneaking to revive |

> Custom items are identified by persistent data, not by name or lore. Renaming or duplicating display text does not create a fake item.

---

## 🔮 The Spawn Time Beacon

Set the beacon once with `/timesteal admin setbeacon`.

- **Right-click** the beacon holding **1 Timestone** → 15-second self ritual → **+6 hours**
- **Sneak + right-click** holding **3 Timestones** → choose a banned player → revive ritual → they return with **6 hours**

Rituals broadcast a warning to nearby players, require you to stay inside the ritual ring, and cancel if you move away, take damage, die, quit, or break the beacon.

The ritual is fully animated with vanilla particles:

- counter-rotating color-transition arcs
- a rising double helix of dust
- an end-rod light beam and enchant glyphs
- firework crown sparks and soul-fire embers
- expanding shockwave pulses
- a triple-ring, light-pillar finale with layered sound

An idle aura keeps the beacon feeling alive between rituals (toggle with `beacon.idle-particles`).

---

## 🧭 Quests

### Global quests (rotating, server-wide)

| Quest | Objective |
|---|---|
| Bounty Hunter | Survive 5 minutes while Glowing |
| Dragon Slayer | Deal 150 damage to the Ender Dragon |
| Mob Massacre | Kill 50 hostile mobs |
| Nether Sprinter | Reach Y=120 in the Nether |
| Treasure Seeker | Mine Ancient Debris first |

### Personal contracts (private, per player)

| Contract | Objective |
|---|---|
| Crossbow Marksman | Kill a player with a crossbow |
| Villager Tycoon | Trade with 5 unique villagers |
| Enderman Hunter | Kill 25 Endermen |
| Master Brewer | Brew 5 splash potions |
| Deep Diver | Mine 12 diamond ore |
| Nether Strider | Travel 2,000 blocks in the Nether |

Open the quest menu with **`/quest`** to see live progress bars, time remaining, and rewards.

---

## 📦 Installation

### Requirements

- **Paper** 1.21 or newer (tested on Paper 26.3)
- **Java 21+**
- A world with a placed **Beacon** for rituals

### Steps

1. Download or build `TimestealSMP-1.0.0.jar`.
2. Drop it into your server's `plugins/` folder.
3. Start the server once to generate `config.yml` and `messages.yml`.
4. Set the beacon in-game while looking at it:

   ```
   /timesteal admin setbeacon
   ```

   Or specify coordinates:

   ```
   /timesteal admin setbeacon <world> <x> <y> <z>
   ```

5. Restart or run `/timesteal admin reload`.

### Build from source

```bash
git clone <your-repo-url>
cd TimestealSMP
mvn clean package
```

The shaded jar is written to:

```
target/TimestealSMP-1.0.0.jar
```

Requires Maven and a JDK 21 toolchain.

---

## 🕹 Commands

### Player commands

| Command | Description |
|---|---|
| `/time` | Show your remaining time |
| `/time help` | Clickable command help |
| `/time withdraw <hours>` | Convert time into a Time Bottle |
| `/time withdraw stone [amount]` | Convert time into Timestones (6h each) |
| `/time transfer <player> <hours>` | Transfer time to another online player |
| `/quest` | Open the quest menu |
| `/timer`, `/tt` | Aliases for `/time` |

### Admin commands

| Command | Description |
|---|---|
| `/timesteal admin setbeacon [world x y z]` | Set the Spawn Time Beacon |
| `/timesteal admin unban <player>` | Revive a banned player |
| `/timesteal admin settime <player> <hours>` | Set a player's timer |
| `/timesteal admin give <player> <item> [amount]` | Grant a custom item |
| `/timesteal admin reload` | Reload config, messages, and recipes |
| `/ts` | Alias for `/timesteal` |

Items for `/timesteal admin give`: `time_bottle`, `chrono_vial`, `timestone`, `timestone_shard`.

---

## 🔐 Permissions

| Permission | Default | Description |
|---|---|---|
| `timesteal.use` | everyone | View time and use the HUD |
| `timesteal.withdraw` | everyone | Withdraw time into bottles |
| `timesteal.items.use` | everyone | Use time items |
| `timesteal.quest` | everyone | Open the quest menu |
| `timesteal.beacon.use` | everyone | Use the Spawn Time Beacon |
| `timesteal.admin` | operators | Full administrative access |
| `timesteal.*` | operators | Wildcard for all permissions |

---

## ⚙️ Configuration

All gameplay values live in `config.yml`. Defaults are tuned for a small SMP:

```yaml
starting-time-seconds: 86400        # 24h
save-interval-seconds: 300
offline-drain-multiplier: 0.25
offline-drain-max-hours: 168

storage:
  type: sqlite                      # sqlite | mysql

combat:
  tag-seconds: 30
  steal-percent: 0.20
  min-steal-seconds: 3600
  max-steal-seconds: 21600
  anti-farm-hours: 2

death:
  environment-penalty-seconds: 7200

beacon:
  ritual-seconds: 15
  radius: 10.0
  warn-radius: 100.0
  self-boost-seconds: 21600
  revive-time-seconds: 21600
  particle-interval-ticks: 5
  idle-particles: true
```

Every message in `messages.yml` supports **MiniMessage** formatting and `{placeholder}` values. Missing keys fall back to the bundled defaults, so updating the plugin does not break an older messages file.

### Storage

- **SQLite** — default, no setup. Stored in `plugins/TimestealSMP/timesteal.db`.
- **MySQL** — set `storage.type: mysql` and fill in the host, database, and credentials.

---

## 🏗 Project structure

```
src/main/java/com/timesteal/smp/
├── TimeStealSMPPlugin.java     Entrypoint and service wiring
├── config/                     Typed config + MiniMessage rendering
├── storage/                    SQLite/MySQL backends (HikariCP)
├── time/                       Timer economy and formatting
├── combat/                     Combat tags and anti-farm tracking
├── hud/                        ActionBar + nametag countdown
├── items/                      PDC items, lore, recipes
├── beacon/                     Rituals, animation, revive GUI
├── quest/                      Global quests + personal contracts
├── listeners/                  Bukkit event integration
└── commands/                   /time, /quest, /timesteal
```

The `.context/` folder contains the full design, architecture, task board, configuration reference, and development log for the project.

---

## 🧪 Design notes

- **No NMS** — built entirely against the Paper API.
- **Thread-safe economy** — timers decrement asynchronously; HUD, particles, and inventories run on the main thread.
- **PDC-first item identity** — display name and lore are never trusted for item identity.
- **Central message renderer** — placeholders are bound with Adventure `TagResolver` and unparsed values, so player names cannot inject MiniMessage.
- **No resource pack** — all visuals use vanilla particles, sounds, and lighting.

---

## 🤝 Contributing

Issues and pull requests are welcome. Please read [`CONTRIBUTING.md`](CONTRIBUTING.md), keep changes consistent with the existing package structure, update the relevant `.context/` files, and run `mvn clean package` before opening a PR.

---

## 📄 License

This project is licensed under the **MIT License** — see [`LICENSE`](LICENSE) for details.

You are free to use, modify, and distribute the plugin, including commercially, as long as the copyright notice and license text are preserved.
