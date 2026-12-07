# Changelog

All notable changes to TimestealSMP are documented here.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- `/time withdraw stone [amount]` (and `/time withdrawstone`) to withdraw time as Timestones (`items.timestone.withdraw-seconds`).
- `/time transfer <player> <hours>` (with `send` and `pay` aliases) to transfer time between online players.
- `timesteal.transfer` permission and tab completion for new `/time` subcommands.

### Fixed

- `/time check` without arguments now displays usage instead of `Unknown player: ?`.
- Updated `/time help` clickable lines and usage messages to include Timestone withdrawal and time transfer.

## [1.0.0] - 2026-12-05

### Added

- Time-economy core: per-player countdown, offline drain, elimination, and bans.
- PvP time stealing with combat tags and anti-farm cooldowns.
- ActionBar and nametag HUD with urgency colors.
- Spawn Time Beacon self ritual (+6h) and revive ritual (3 Timestones).
- Vanilla particle/sound beacon animation with idle aura — no resource pack.
- Global rotating quests and private personal contracts with progress GUI.
- Custom PDC items: Time Bottle, Chrono-Vial, Timestone, Timestone Shard.
- SQLite and MySQL storage backends via HikariCP.
- MiniMessage messages with safe placeholder rendering and bundled-key fallback.
- Exploit guards for anvils, grindstones, smithing tables, and vanilla crafting.
- Clickable command help, quest GUI close/refresh buttons, and ritual titles.
- JUnit 5 test suite and Maven build configuration.

[Unreleased]: https://github.com/DevPratham404/TimeSteal/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/DevPratham404/TimeSteal/releases/tag/v1.0.0
