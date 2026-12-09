# OmniCodex

OmniCodex is a Paper RPG collection and discovery codex plugin for Minecraft 1.21+ servers. Players unlock unique item, monster, and exploration entries once per identity, complete thematic bundles and progression milestones, and claim rewards from an in-game Reward Inbox.

## Highlights

- **Ready out of the box**: Ships with 18 curated RPG entries across Monsters, Weapons/Relics, and Exploration, 3 themed bundles (`bestiary-vanguard`, `armory-relics`, `explorers-atlas`), and 5 progression milestones with vanilla rewards.
- **Unique discovery tracking**: Powered by async SQLite storage (`WAL` mode) with Paper runtime library loading (`org.xerial:sqlite-jdbc:3.45.3.0`) so the plugin JAR stays lightweight.
- **In-game Library and Admin GUI**: Players browse categories, bundles, entry lore, and pending rewards via `/omnicodex`; administrators use `/omnicodex admin` to inspect catalog metrics, unlock sample entries, validate configs, and hot-reload.
- **Flexible catalog engine**: Combine hand-authored YAML definitions (`entries.yml`, `bundles.yml`, `milestones.yml`) with auto-synced MMOItems and MythicMobs entries (`/omnicodex sync items|mobs`).
- **Non-blocking update checker**: Queries Modrinth (and optionally SpigotMC) off the main thread on startup, notifies joining admins with `omnicodex.admin`, and reports status via `/omnicodex version`.
- **Optional hooks**: MMOItems, MythicLib, MythicMobs, PlaceholderAPI, Vault, and OmniDungeon.

## Requirements

- Paper 1.21+ (compiled against Paper 1.21.4, compatible with 1.21.4 through 26.1+)
- Java 21
- Optional integrations: MMOItems, MythicLib, MythicMobs, PlaceholderAPI, Vault, OmniDungeon

## Installation

1. Drop `OmniCodex-1.0.0.jar` into your server's `plugins/` directory.
2. Start the server. Paper downloads `sqlite-jdbc` automatically via `plugin.yml` `libraries`, and OmniCodex writes default `config.yml`, `entries.yml`, `bundles.yml`, `milestones.yml`, and `messages.yml`.
3. Run `/omnicodex` (or `/codex`, `/oc`) in-game to open the Library GUI.
4. Run `/omnicodex admin` to open the Admin Panel, or `/omnicodex admin sample <player>` to unlock sample entries for testing.

## Commands

| Command | Description | Permission |
| --- | --- | --- |
| `/omnicodex` (aliases `/codex`, `/oc`) | Open the OmniCodex Library GUI | `omnicodex.use` |
| `/omnicodex library [category]` | Open a specific category menu | `omnicodex.use` |
| `/omnicodex bundle <id>` | Open a bundle progress screen | `omnicodex.use` |
| `/omnicodex stats` | Show your collection progress | `omnicodex.use` |
| `/omnicodex rewards` | Open the Reward Inbox | `omnicodex.use` |
| `/omnicodex version` | Show plugin version and update status | `omnicodex.use` |
| `/omnicodex admin [gui]` | Open the in-game Admin Panel | `omnicodex.admin` |
| `/omnicodex admin sample [player]` | Unlock 1 sample entry per category for a player | `omnicodex.admin.grant` |
| `/omnicodex admin stats [player]` | Inspect catalog totals and player progress | `omnicodex.admin` |
| `/omnicodex admin reload` | Reload config, messages, and catalog YAML files | `omnicodex.admin.reload` |
| `/omnicodex admin validate` | Print catalog validation report | `omnicodex.admin.validate` |
| `/omnicodex grant <player> <entry>` | Grant a specific entry discovery | `omnicodex.admin.grant` |
| `/omnicodex reset <player> <entry> confirm` | Remove a discovery from a player | `omnicodex.admin.reset` |
| `/omnicodex sync <items\|mobs>` | Generate entries from MMOItems or MythicMobs | `omnicodex.admin.sync` |

## Configuration

- `config.yml`: SQLite database path, `unknown-entry-mode` (`HIDDEN`, `SILHOUETTE`, `NAME_ONLY`), debounce/dedupe timings, and `update-checker` settings.
- `entries.yml`: Authored item, mob, and exploration entries.
- `bundles.yml`: Explicit and selector-matched bundles with `ALL` or `THRESHOLD` completion rules.
- `milestones.yml`: Global, kind-scoped, or category-scoped progression milestones.
- `messages.yml`: Chat prefix, notifications, version messages, and GUI inventory titles.

## Building from Source

```bash
./gradlew clean test assemble --no-daemon -Dorg.gradle.jvmargs="-Xmx896m -XX:MaxMetaspaceSize=320m"
```

The shaded plugin JAR is produced at `build/libs/OmniCodex-1.0.0.jar`.

Release publishing is automated via `.github/workflows/release-publish.yml` (`Kira-NT/mc-publish@v3.3` and `funnyboy-roks/modrinth-auto-desc@v1`) as well as the `modrinth` Gradle plugin (`com.modrinth.minotaur`).

## License

MIT License. See [LICENSE](LICENSE).
