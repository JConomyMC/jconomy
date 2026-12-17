# JConomy API

The public extension API for [JConomy](../README.md). Use this to extend JConomy from a separate plugin jar — without modifying or forking JConomy itself.

Full API documentation is available as Javadoc.

## What you can do with the API

- Register custom services (storage backends, formatters, repositories) via dependency injection
- Receive a callback once all services are ready via `onServicesReady()`
- Keep your settings in JConomy's `config.yml` and migrate them between versions of your extension
- Replace JConomy's storage, and prepare your own storage at startup

## Getting started

Add `jconomy-api` as a Maven dependency (scope `provided`):

```xml
<dependency>
    <groupId>com.jellyrekt.jconomy</groupId>
    <artifactId>jconomy-api</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <scope>provided</scope>
</dependency>
```

Create a class that extends `JConomyExtension`:

```java
public class MyExtension extends JConomyExtension {

    @Override
    public String getName() {
        return "my-extension";
    }

    @Override
    public void configureServices(JConomyServiceBuilder builder) {
        // Register your services here
        builder.addSingleton(AccountRepository.class, MyAccountRepository.class);
        builder.addSingleton(AccountNameRepository.class, MyAccountNameRepository.class);
    }
}
```

Package the class in a jar and drop it in `plugins/JConomy/extensions/`. JConomy will load it automatically on startup.

### Register your extension entry point

JConomy discovers extensions using Java ServiceLoader. Your jar must include this descriptor file:

`META-INF/services/org.jconomy.JConomyExtension`

The file content should list one implementation class per line:

```text
com.example.MyExtension
com.example.AnotherExtension
```

You can register multiple `JConomyExtension` implementations in one jar.
JConomy also supports loading from any number of jars in `plugins/JConomy/extensions/`.

## Configuration

Extensions keep their settings in JConomy's `config.yml`, under keys they own and document, such as `storage.mysql.*` for a MySQL extension. Resolve `JConomyConfig` from the service provider to read them. `set` changes a value in memory, and `save` writes `config.yml`.

### Migrating your keys

Config migration is opt-in. To rename keys or write defaults on first install, register a migration sequence in `configureServices`:

```java
builder.addSingleton(JConomyConfigMigrationSequence.class,
        JConomyConfigMigrationSequence.builder("storage.mysql.config-version")
                .addNext(config -> config.set("storage.mysql.host", "localhost"))
                .build());
```

At startup, JConomy migrates its own keys, then runs every registered sequence in order, then saves `config.yml` once. Each migration runs once; the version path, a key your extension owns, records how many have been applied. Only add migrations to the end of a released sequence. A migration must not call `save`. If a migration fails, JConomy disables itself and leaves `config.yml` unchanged.

## Storage

To store accounts or balances elsewhere, register your own `AccountRepository` and `BalanceRepository` in `configureServices`. Your registration replaces JConomy's SQLite one, and JConomy doesn't create `jconomy.db` for a repository it doesn't use.

If your storage needs preparing, such as creating or migrating a schema, have the repository implement `PreparableStorage`. At startup, after config migrations and before `onServicesReady`, JConomy calls `prepareStorage()` on each repository it uses that implements it. Do this work there, not in the constructor. If it throws, JConomy disables itself. Two repositories that share one database are each prepared, so preparation must tolerate running twice.

## Snapshots

> [!WARNING]
> Snapshot builds are **unstable** and may change or break at any time. Do not use them in production.

To resolve snapshot versions, add the Central snapshot repository to your project:

```xml
<repositories>
    <repository>
        <id>central-snapshots</id>
        <url>https://central.sonatype.com/repository/maven-snapshots/</url>
        <snapshots><enabled>true</enabled></snapshots>
        <releases><enabled>false</enabled></releases>
    </repository>
</repositories>
```
