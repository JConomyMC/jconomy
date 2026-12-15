# JConomy Default Implementations

The internal implementation module for [JConomy](../README.md). Provides production-ready default implementations for all core abstractions defined in `jconomy-api`.

## Purpose

This module contains:

- **Default implementations** for storage, configuration, and presentation
- **Bootstrap wiring** via `JConomyImplRegistrar` — centralized registration of all default services
- **Unit tests** validating each implementation in isolation

The plugin module (`jconomy-plugin`) delegates to this module's bootstrap registrar during service setup, ensuring consistent behavior across all JConomy instances.

## Architecture

### Storage
- `SqliteConnectionFactory`, `SqliteMigrator` — SQLite schema management and connections
- `SqliteAccountRepository`, `SqliteBalanceRepository` — persistent storage
- `DefaultFlushRegistry` — runs every registered flush, such as writing pending balance changes

### Configuration
- `DefaultFeatureToggles` — feature toggles (currently unused; reserved for future feature gating)
- `DefaultVaultLegacyAdapterConfig` — legacy Vault adapter enabled/disabled flag
- `DefaultJConomyConfig` — main config wrapper around Bukkit YAML; a section missing from `config.yml` reads as empty, so callers get their defaults
- `YamlEconomyConfig` — per-currency formatting and display names

### Presentation
- `DefaultNumberFormatter` — grouping and fractional digit formatting
- `DefaultCurrencyFormatter` — currency symbol and name substitution

### Bootstrap
- `JConomyImplRegistrar` — registers all defaults with a `JConomyServiceRegistrar`
  - Called by the plugin's `JConomyProviderFactory` while it builds the service provider
  - Ensures consistent DI wiring across installations

## Testing

Each implementation has unit tests with real or in-memory dependencies:
- Configuration read from in-memory YAML (e.g., `YamlEconomyConfigTests`)
- In-memory SQLite tests for storage (e.g., `SqliteAccountRepositoryTests`)

Run tests:
```bash
mvn -pl jconomy-impl test
```

## Dependencies

- **jconomy-api** — contracts
- **Bukkit API (provided)** — for config section wrappers
- **SQLite JDBC** — in-memory and file-based storage
- **JUnit 5 + Mockito** — testing
- **commons-lang** — utility functions
- **com.jellyrekt.storage** — config provider wrappers

## Not in this module

Plugin-specific concerns stay in `jconomy-plugin`:
- Caching and data access (`LruAccountCache`, `LruBalanceCache`, `CachedAccountRepository`, `DefaultBalanceAccess`) and cache settings (`CacheConfig`)
- Command registration and execution
- Event listeners (player join, etc.)
- Extension loading
- Service registration orchestration

Extension-facing contracts stay in `jconomy-api`:
- Service abstractions (`AccountRepository`, `BalanceRepository`, etc.)
- Extension lifecycle (`JConomyExtension`)
- Dependency injection API (`JConomyServiceBuilder`, `JConomyServiceProvider`)
