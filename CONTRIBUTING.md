# Contributing to TimestealSMP

Thanks for taking the time to improve TimestealSMP!

## Before you start

- Read the project context in `.context/` — it documents gameplay, architecture, configuration, and design decisions.
- Check the task board (`.context/03_TASK_BOARD.md`) and existing issues to avoid duplicate work.
- For large changes, open an issue first so the approach can be discussed.

## Development setup

Requirements:

- JDK 21
- Maven 3.9+
- A Paper 1.21+ test server

Build and run the test suite:

```bash
mvn clean package
```

The shaded plugin jar is written to `target/TimestealSMP-1.0.0.jar`.

## Coding guidelines

- Target **Java 21** and the **Paper API** only — no NMS or CraftBukkit imports.
- Keep all Bukkit world/player/inventory calls on the main thread.
- Keep JDBC/HikariCP work off the main thread, except startup schema setup and shutdown flush.
- Identify custom items by persistent data (PDC), never by display name or lore.
- Route player-facing text through `Messages` and MiniMessage; never show raw `{placeholders}`.
- Match the existing package structure, naming, and formatting.

## Pull requests

1. Fork the repository and create a feature branch.
2. Make focused commits with clear messages.
3. Update the relevant `.context/` Markdown files.
4. Run `mvn clean package` and make sure all tests pass.
5. Open a pull request describing the change and how it was tested.

## Reporting bugs

Include:

- Paper version and Java version
- Plugin version
- Steps to reproduce
- Expected vs. actual behavior
- Relevant server log lines or stack traces
