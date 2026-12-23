# JConomy

_Design economies, not storage systems._

JConomy is a shared economy infrastructure layer for Minecraft servers running Spigot, Paper, and compatible platforms.

**The next gameplay system shouldn't require another persistence implementation.**

JConomy provides a shared backend for currencies and other quantity-like systems, allowing plugins to focus on gameplay while JConomy handles persistence, formatting, and integration.

**Think beyond money.** Gold. Event tokens. Faction reputation. Guild prestige. Honor. Seasonal points. Premium credits.

If your plugin needs to track a number that belongs to a player, JConomy can provide the infrastructure behind it.

## Why JConomy?

Minecraft servers often evolve beyond a single currency.

You might introduce:

- Premium currencies
- Event tokens
- Faction reputation
- Guild prestige
- Seasonal points
- Dungeon keys
- Honor systems
- Custom reward systems

As servers grow, new gameplay systems often bring new persistence layers with them.

One plugin stores balances in YAML. Another uses SQLite. A third defines its own database schema.

Over time, economy infrastructure becomes fragmented and increasingly difficult to maintain.

JConomy centralizes that infrastructure so that new systems can build on a shared foundation instead of reinventing it.

Your plugins remain responsible for gameplay mechanics. JConomy takes care of the plumbing.

**No duplicate infrastructure. No reinventing economy systems.**

## What it is

JConomy is a shared economy infrastructure layer.

It provides the services needed to define, persist, and expose currencies and other balance-like systems to plugins throughout your server ecosystem.

JConomy handles:

- Persistent storage
- Currency definition and formatting
- VaultUnlocked integration
- Optional Vault compatibility for legacy plugins
- Shared account management
- Storage backend abstraction
- An extension API for extending functionality without forking the plugin

## What it isn't

JConomy is **not** a complete economy suite.

It intentionally does not provide:

- `/pay`
- `/balance`
- `/eco`
- `/baltop`
- Administrative economy commands
- Economy GUIs

Those are application concerns.

Different currencies often have different rules governing how they are earned, transferred, consumed, and administered. JConomy focuses exclusively on shared infrastructure, leaving gameplay behavior to the plugins that define it.

Continue using the economy applications and commands that already fit your server.

## Who is it for?

### Plugin developers

You build plugins that track balances, points, reputation, prestige, influence, or other quantity-like values.

Instead of creating another repository, database schema, migration strategy, and formatting system, build against VaultUnlocked and let JConomy handle the infrastructure.

### Growing servers

Your server already has multiple plugins maintaining their own balance data, and you'd prefer future systems to share a common backend.

JConomy lets you stop creating new silos without requiring you to migrate existing ones.

### Existing economy users

Already happy with Essentials or another traditional economy plugin?

Keep it.

JConomy does not require you to replace your existing economy provider. Existing systems can continue to operate exactly as they do today while new systems take advantage of shared infrastructure.

## Is JConomy for me?

JConomy is probably a good fit if:

- You're developing custom plugins with economy mechanics.
- Your server uses multiple balance-like systems.
- You want new gameplay systems to share common infrastructure.
- You're tired of implementing persistence every time you introduce a new currency, reputation system, or point-based mechanic.

JConomy may be more flexibility than you need if:

- Your server uses a single currency.
- You're happy with your existing economy plugin.
- Your server relies entirely on off-the-shelf plugins.
- You have no plans to introduce custom balance-driven systems.

JConomy is infrastructure.

If you're building custom gameplay experiences, JConomy gives those systems a shared foundation. If your existing setup already meets your needs, there's no reason to replace it.

## Requirements

- Spigot / Paper 1.21+
- Java 21+
- VaultUnlocked
- Vault (optional, for legacy compatibility)

## Features

- **Multi-currency support** — Define any number of currencies in `config.yml`.
- **Per-world accounts** — Track balances per world, with configurable default-world behavior.
- **Flexible formatting** — Configure symbols, grouping separators, decimal precision, rounding, and display templates.
- **VaultUnlocked integration** — Expose currencies to VaultUnlocked-aware plugins.
- **Optional Vault compatibility** — Expose a selected currency to legacy Vault plugins when explicitly enabled.
- **Account caching** — Reduce disk access through configurable in-memory caching.
- **Storage abstraction** — Separate gameplay logic from persistence concerns.
- **Extension API** — Extend JConomy with custom storage backends and integrations without forking the project.

## Installation

1. Drop `JConomy.jar` into your `plugins/` folder.
1. Install VaultUnlocked.
1. Start the server to generate the default configuration.
1. Define your currencies and restart the server.

## Configuration overview

The generated `config.yml` is fully documented.

Key settings include:

| Key                    | Description                                             |
|------------------------|---------------------------------------------------------|
| `default-world`        | World used for default balance lookups.                 |
| `default-currency`     | Currency exposed through the optional Vault adapter.    |
| `currencies.<name>`    | Currency definitions, formatting, and display settings. |
| `cache.lru-limit`      | Maximum number of cached accounts.                      |
| `legacy-vault.enabled` | Whether to register the legacy Vault adapter.           |

## Extension API

JConomy provides an extension model for adding new capabilities without modifying the core plugin.

Examples include:

- Additional storage backends
- Custom integrations
- Supplemental services

See the API documentation for more information.

## Spigot Integration Harness

JConomy includes an opt-in Spigot integration harness for end-to-end validation against a real server runtime. The harness is the `jconomy-extension-testing` module, so extensions built in other repositories can use it too.

Normal unit tests remain unchanged:

```bash
mvn test
```

Spigot integration tests are opt-in and run during `verify`:

```bash
mvn verify -Djconomy.integration.spigot=true
```

### Prerequisites

- Docker installed and running (integration run fails fast if unavailable).
- Java 21+.
- Network access on first run for BuildTools and any uncached artifacts.
- A valid artifact lock file at `jconomy-extension-testing/src/main/resources/integration/spigot/artifacts-lock.json`.

### Writing a Test

`JConomyTestServer` is the module's public API. A test builds a server from a JConomy jar, runs console commands over RCON, stops the server, and then checks files in JConomy's data folder:

```java
JConomyTestServer server = JConomyTestServer.builder("jconomy-spigot-basic")
        .jconomyJar(Path.of(System.getProperty("jconomy.plugin.jar")))
        .knownPlayers("Alice", "Bob")
        .start();
try {
    assertTrue(server.execute("jconomy account create Alice").contains("Created account for Alice"));
} finally {
    server.stop();
}
// check files under server.pluginDataFolder()
server.deleteWorkspace();
```

Known players are given saved player data, so commands resolve them by name as if they had joined before. The server always gets VaultUnlocked, which JConomy depends on. `deleteWorkspace()` is reached only when the test's assertions pass, so a failed run's workspace is kept.

To test an extension, install its jar and seed the settings it reads from JConomy's config:

```java
JConomyTestServer server = JConomyTestServer.builder("mysql-storage")
        .jconomyJar(jconomyJar)
        .extensionJars(Path.of("target", "mysql-storage.jar"))
        .jconomyConfig("""
                storage:
                  mysql:
                    host: db
                """)
        .start();
```

Extension jars are copied into `plugins/JConomy/extensions/`. The YAML becomes `plugins/JConomy/config.yml`; keys it leaves out keep JConomy's defaults.

When an extension needs another service, such as a database, the test runs that service itself, for example with a Testcontainers module. Put the service and the server on one Docker network, and point the extension's settings at the service's network alias:

```java
try (Network network = Network.newNetwork();
     MySQLContainer mysql = new MySQLContainer("mysql:8.4").withNetwork(network).withNetworkAliases("db")) {
    mysql.start();
    JConomyTestServer server = JConomyTestServer.builder("mysql-storage")
            .jconomyJar(jconomyJar)
            .extensionJars(extensionJar)
            .dockerNetwork(network.getId())
            .jconomyConfig("""
                    storage:
                      mysql:
                        host: db
                        port: 3306
                    """)
            .start();
    // run commands, then stop the server before the service
}
```

The test reaches the same service from the host through its mapped port (for MySQL, `mysql.getJdbcUrl()`), to seed data or check what the extension wrote.

Outside this repository, depend on the snapshot from Maven Central's snapshot repository. It's snapshot-only until its first release.

```xml
<repositories>
    <repository>
        <id>central-snapshots</id>
        <url>https://central.sonatype.com/repository/maven-snapshots/</url>
        <releases><enabled>false</enabled></releases>
        <snapshots><enabled>true</enabled></snapshots>
    </repository>
</repositories>

<dependency>
    <groupId>org.jconomy</groupId>
    <artifactId>jconomy-extension-testing</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <scope>test</scope>
</dependency>
```

The test also needs JConomy itself. Its snapshot is published to the same repository as `org.jconomy:jconomy-plugin`. Copy it into `target/` before the integration tests run, and pass its path to them:

```xml
<plugin>
    <artifactId>maven-dependency-plugin</artifactId>
    <executions>
        <execution>
            <id>copy-jconomy</id>
            <phase>pre-integration-test</phase>
            <goals>
                <goal>copy</goal>
            </goals>
            <configuration>
                <artifactItems>
                    <artifactItem>
                        <groupId>org.jconomy</groupId>
                        <artifactId>jconomy-plugin</artifactId>
                        <version>1.0.0-SNAPSHOT</version>
                        <destFileName>JConomy.jar</destFileName>
                    </artifactItem>
                </artifactItems>
                <outputDirectory>${project.build.directory}</outputDirectory>
            </configuration>
        </execution>
    </executions>
</plugin>

<plugin>
    <artifactId>maven-failsafe-plugin</artifactId>
    <configuration>
        <systemPropertyVariables>
            <jconomy.plugin.jar>${project.build.directory}/JConomy.jar</jconomy.plugin.jar>
        </systemPropertyVariables>
    </configuration>
</plugin>
```

The test then reads it with `Path.of(System.getProperty("jconomy.plugin.jar"))`. JConomy's own tests get the same property for the jar they build.

### Artifact Pinning

External artifacts are pinned through `artifacts-lock.json`.

- URLs and versions are read from the lock manifest.
- SHA-256 checks are required and enforced.
- The `plugins` list is a catalog: each test chooses the plugins its server gets by name. Chosen plugins are downloaded, verified and cached under `plugins/<name>/<version>/` in the cache root, then installed next to JConomy. The basic test installs VaultUnlocked, which JConomy depends on.

### Cache and Run Directories

Reusable artifacts are cached outside per-run server workspaces.

Cache root resolution order:

1. `-Djellyrekt.test.cache=<path>`
2. `JELLYREKT_TEST_CACHE=<path>`
3. `~/.jellyrekt/test-cache`

Per-test run workspaces are created under `target/integration-runs` and include disposable runtime state (logs, world data, copied jars, generated server files).

### Spigot Builds

The harness builds Spigot with BuildTools inside the runtime container, and caches the result per Spigot version and BuildTools release under `servers/spigot/<version>/buildtools-<release>/spigot.jar`. Only the first run for a version and release builds Spigot; later runs reuse the cached jar.

- The harness prints the BuildTools container name; follow the build with `docker logs -f <name>`.
- A build that takes longer than 30 minutes is stopped and fails the test. Change the limit with an ISO-8601 duration:

```bash
-Djconomy.integration.buildTools.timeout=PT45M
```

### Server Container

The harness runs the Spigot server with [Testcontainers](https://testcontainers.com/). The run workspace is mounted into the container, so the server's files, including `logs/latest.log`, are in the run directory. RCON is published on a free host port.

The container runs the `jellyrekt-minecraft-test-runtime` image. If it's missing, the harness builds it from the Dockerfile bundled in the module, copied to `docker/runtime/` in the cache root.

Testcontainers also starts a `testcontainers/ryuk` container. It removes the server container when the test ends, even if the test JVM is killed, and then removes itself.

### Cleanup Policy

- Default: delete per-run workspace after successful test.
- Preserve per-run workspace after failed test.
- Preserve all run workspaces with:

```bash
-Djconomy.integration.keepRuns=true
```

Persistent cache artifacts are not deleted by run cleanup.

### Typical Failure Modes

- Docker unavailable: integration run fails immediately with a preflight error.
- Server exits during startup: the test fails as soon as the container stops. Read `logs/latest.log` in the run workspace, which is kept after a failure.
- Lock file placeholders still present: integration run fails before download/build steps.
- Missing plugin artifact: verify package output exists for the plugin module.

## Account Lock Tests

`vault-account-lock-tests` checks a VaultUnlocked economy provider against the rules for `Economy.withAccountLock`. It doesn't depend on JConomy, so any provider can use it. JConomy runs it against its own economy.

Extend `AccountLockTests` and supply the economy to test:

```java
class MyEconomyAccountLockTests extends AccountLockTests {

    private final Economy economy = new MyEconomy();

    @Override
    protected Economy economy() {
        return economy;
    }
}
```

If the provider also has an economy for the legacy Vault API, override `legacyEconomy()` to check that too. The legacy tests are skipped otherwise. Changes the provider makes itself, such as its commands, can't be reached through the API, so the provider tests those on its own.

The tests need JUnit 6 and Java 17. The provider's build supplies `VaultUnlockedAPI` and the Bukkit API. The artifact is snapshot-only until its first release, in the same repository as `jconomy-extension-testing` above:

```xml
<dependency>
    <groupId>org.jconomy</groupId>
    <artifactId>vault-account-lock-tests</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <scope>test</scope>
</dependency>
```
