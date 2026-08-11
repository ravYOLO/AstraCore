# AstraCore — Modular Server Core for Paper 1.16.5+

AstraCore is a modular plugin framework for Paper servers built on a small, dependency-light core. It ships with its own event bus, a SQLite database layer with automatic schema migrations, a caching layer, and a config system with versioned migrations. The plugin bundles seven ready-to-use modules: Economy (multi-currency), Clans (wars, alliances, clan chat, clan bank), Chunk Claims, Quests, Jobs, Auction House, and Audit Log.

## Features

- **Module system** — every feature is a `CoreModule` registered with the `ModuleManager`; modules can be enabled, disabled, and reloaded independently.
- **EventBus** — a lightweight internal event bus (`AstraEvent` / `AstraListener`) used for cross-module communication, for example economy transactions and audit logging.
- **SQLite storage** — all persistent data lives in a single SQLite database (`sqlite-jdbc`), configured in `config.yml`.
- **Schema migrations** — `SchemaMigrator` tracks per-module schema versions in a `schema_version` table and applies pending DDL automatically on startup.
- **Config migration** — every config file carries a `config-version` key; `MigrationManager` applies registered upgrade steps when a server upgrades the plugin.
- **Cache layer** — `CacheManager` provides typed, thread-safe caches (`ConcurrentHashMap` backed) shared by modules, flushed on disable.
- **Bilingual messages** — `MessageManager` reads `messages_en.yml` / `messages_ru.yml` with a fallback to English and placeholder substitution (`%key%`).
- **GUI factory** — `GuiFactory` builds Bukkit inventory GUIs used by the Auction House and other modules.
- **Soft-depend hooks** — declares soft dependencies on Vault and PlaceholderAPI; the Clans module routes economy calls through an `EconomyProxy`.

## Architecture

The plugin entry point is `com.astra.core.AstraCorePlugin` (a `JavaPlugin`). On enable it boots the core services in order: `ConfigManager`, `Database`, `SchemaMigrator`, `ModuleManager`, `CacheManager`, `EventBus`, `GuiFactory`, and `MessageManager`, then registers all seven modules, runs pending schema migrations, enables the modules, and wires the `/astra` admin command.

- **ModuleManager / CoreModule** — a module is a class extending `CoreModule(plugin, id, displayName)` implementing `onEnable()`, `onDisable()`, and optionally `onReload()`. Modules register their schema DDL and config files in their constructor and can be listed via `/astra modules`.
- **EventBus** — synchronous, cancellable event dispatch. Listeners are registered per event type with `register(Class, AstraListener)` and fired with `fire(event)`; a cancelled event stops further dispatch. Example: `EconomyTransactionEvent` is fired by the Economy module and consumed by the Audit module.
- **Database + SchemaMigrator** — `Database` wraps the JDBC connection (SQLite by default). `SchemaMigrator.register(module, ddl...)` queues migrations; `run()` creates `schema_version` if needed and applies only the pending statements per module.
- **ConfigManager / MigrationManager** — `ConfigManager.register(id, fileName)` loads a YAML file from disk (copying the bundled default on first run) and applies any registered migrations. `MigrationManager.register(configId, fromVersion, consumer)` upgrades old files in a chain until `config-version` matches.
- **CacheManager** — `create(id)` returns a typed `Cache<K, V>` with `get`, `put`, `remove`, `contains`, `snapshot`, and `clear`. All caches are cleared on shutdown.
- **MessageManager** — locale is selected by the `locale` key in `config.yml` (`ru` by default). Missing keys fall back to English; `&` color codes and `%placeholder%` replacements are supported.

## Modules

### Economy
Multi-currency economy with per-currency display names, symbols, default balances, and optional permission gating (e.g. `astra.economy.currency.gems`). Currencies are defined in `economy.yml` (defaults: coins, gems). Commands: `/balance [player]`, `/bal <currency> [player]`, `/pay <player> <amount> [currency]`, `/baltop [page]`, `/eco <give|take|set|reset|log> ...`.

### Clans
Full clan management with invites, joining/leaving, a shared clan bank (`/clan deposit|withdraw`), clan chat (`/clan chat`), wars (`/clan war`) with score-per-kill and rewards, and alliances (`/clan alliance`). Commands: `/clan create|invite|join|leave|info|chat|deposit|withdraw|war|alliance|kick|disband`.

### Chunk Claims
Per-chunk claiming with trusted players, per-claim flags, and rent. Commands: `/claim claim|unclaim|trust|untrust|flags|info`.

### Quests
Config-driven quests (break, kill, and craft types) with material/entity targets, amounts, reward payouts in configured currencies, and optional chained quests. Commands: `/quest list|info`.

### Jobs
Salary-based jobs with per-action XP, base salary and growth rate, and salary payouts on an interval. Commands: `/job list|join|leave|info`.

### Auction House
Time-limited listings with a configurable fee percentage and currency. Commands: `/ah sell <price> [currency]`, `/ah browse`.

### Audit
Persistent audit log of player activity (economy transactions, clan events, and more), with configurable retention. Command: `/audit <player> [module]`.

## Commands

| Command | Description | Permission |
|---|---|---|
| `/astra <version\|modules\|reload>` | Admin: version, module status, config reload | `astra.admin` |
| `/balance [player]` | Check your (or another player's) balance | `astra.economy.command.balance` |
| `/bal <currency> [player]` | Check a specific currency balance | `astra.economy.command.balance` |
| `/pay <player> <amount> [currency]` | Pay another player | `astra.economy.command.pay` |
| `/baltop [page]` | View the richest players | `astra.economy.command.baltop` |
| `/eco <give\|take\|set\|reset\|log> ...` | Admin economy management | `astra.economy.admin` |
| `/clan <create\|invite\|join\|leave\|info\|chat\|deposit\|withdraw\|war\|alliance\|kick\|disband>` | Clan management | `astra.clan` |
| `/claim <claim\|unclaim\|trust\|untrust\|flags\|info>` | Chunk claiming | `astra.claim` |
| `/quest <list\|info>` | Quest management | `astra.quest` |
| `/job <list\|join\|leave\|info>` | Job management | `astra.job` |
| `/ah <sell <price> [currency]\|browse>` | Auction house | `astra.ah` |
| `/audit <player> [module]` | Audit log viewer | `astra.admin` |

## Permissions

| Permission | Description | Default |
|---|---|---|
| `astra.admin` | AstraCore administration (includes `/audit`) | op |
| `astra.economy.command.balance` | Allows checking balances | true |
| `astra.economy.command.pay` | Allows paying other players | true |
| `astra.economy.command.baltop` | Allows viewing the balance top | true |
| `astra.economy.admin` | Access to all economy admin commands | op |
| `astra.economy.currency.gems` | Allows using the gems currency | op |
| `astra.clan` | Allows using clans | true |
| `astra.claim` | Allows claiming chunks | true |
| `astra.quest` | Allows doing quests | true |
| `astra.job` | Allows working jobs | true |
| `astra.ah` | Allows using the auction house | true |

## Configuration

Every module owns a YAML file registered through `ConfigManager`, copied from the plugin jar on first run. All files carry a `config-version` key consumed by `MigrationManager`.

| File | Contents |
|---|---|
| `config.yml` | Database connection (`type: sqlite`, `file: data.db`), `locale` (`ru`/`en`), `cache-flush-seconds` |
| `economy.yml` | Currencies (name, display name, symbol, default balance, permission), `transaction-log-size` |
| `clans.yml` | `war-duration-minutes`, `war-score-per-kill`, `war-reward-currency`, `war-reward-amount`, `max-members` |
| `claims.yml` | Rent price/currency/period, per-claim default flags (mobs, explosions, pvp, fire) |
| `quests.yml` | `daily-reset`, quest definitions (type, target, amount, rewards, chain) |
| `jobs.yml` | `salary-interval-minutes`, job definitions (base salary, growth, currency, XP per action, actions) |
| `auction.yml` | `duration-hours`, `fee-percent`, `currency` |
| `audit.yml` | `retention-days` |
| `messages_en.yml` | All user-facing strings, English |
| `messages_ru.yml` | All user-facing strings, Russian (default locale) |

All user-facing strings support `&` color codes.

## Database

Data is stored in a single SQLite database file (`data.db` by default, path configurable in `config.yml`). Tables are created and upgraded automatically by `SchemaMigrator`: each module registers its DDL statements, and on startup only the pending statements are executed, tracked per module in the `schema_version` table. No manual SQL is required.

## Build

```bash
gradle build
```

- Output: `build/libs/AstraCore-0.1.0.jar` (fat jar including the bundled SQLite driver)
- Bytecode: Java 8 (`options.release = 8`), runtime on Paper 1.16.5+ (built against Paper API 1.17.1)
- Dependencies: `paper-api` (compile only), `sqlite-jdbc` (bundled)
- Optional soft dependencies detected at runtime: Vault, PlaceholderAPI

## License

MIT — see [LICENSE](LICENSE).
