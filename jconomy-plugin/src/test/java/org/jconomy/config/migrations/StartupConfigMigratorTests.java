package org.jconomy.config.migrations;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.configuration.MemoryConfiguration;
import org.junit.jupiter.api.Test;

import org.jconomy.config.migration.JConomyConfigMigrationSequence;

class StartupConfigMigratorTests {

    private static final String MYSQL_VERSION = "storage.mysql.config-version";

    @Test
    void migrate_applies_jconomy_migrations_and_records_their_version() {
        var config = new MemoryConfiguration();

        new StartupConfigMigrator(List.of()).migrate(config);

        assertEquals(1, config.getInt("config-version"));
        assertEquals(10000, config.getInt("cache.lru-limit"));
    }

    @Test
    void migrate_runs_extension_sequences_after_jconomy_migrations() {
        var config = new MemoryConfiguration();
        var versionSeen = new ArrayList<Integer>();
        var sequence = JConomyConfigMigrationSequence.builder(MYSQL_VERSION)
                .addNext(c -> versionSeen.add(c.getInt("config-version")))
                .build();

        new StartupConfigMigrator(List.of(sequence)).migrate(config);

        assertEquals(List.of(1), versionSeen);
    }

    @Test
    void migrate_runs_an_extension_sequence_in_order_and_records_its_version() {
        var config = new MemoryConfiguration();
        var applied = new ArrayList<String>();
        var sequence = JConomyConfigMigrationSequence.builder(MYSQL_VERSION)
                .addNext(c -> applied.add("first"))
                .addNext(c -> applied.add("second"))
                .build();

        new StartupConfigMigrator(List.of(sequence)).migrate(config);

        assertEquals(List.of("first", "second"), applied);
        assertEquals(2, config.getInt(MYSQL_VERSION));
    }

    @Test
    void migrate_does_not_reapply_extension_migrations() {
        var config = new MemoryConfiguration();
        var applied = new ArrayList<String>();
        var sequence = JConomyConfigMigrationSequence.builder(MYSQL_VERSION)
                .addNext(c -> applied.add("first"))
                .build();
        var migrator = new StartupConfigMigrator(List.of(sequence));

        migrator.migrate(config);
        migrator.migrate(config);

        assertEquals(List.of("first"), applied);
    }

    @Test
    void migrate_lets_a_migration_write_default_keys() {
        var config = new MemoryConfiguration();
        var sequence = JConomyConfigMigrationSequence.builder(MYSQL_VERSION)
                .addNext(c -> c.set("storage.mysql.host", "localhost"))
                .build();

        new StartupConfigMigrator(List.of(sequence)).migrate(config);

        assertEquals("localhost", config.getString("storage.mysql.host"));
    }

    @Test
    void migrate_keeps_each_extension_sequence_on_its_own_version() {
        var config = new MemoryConfiguration();
        var mysql = JConomyConfigMigrationSequence.builder(MYSQL_VERSION)
                .addNext(c -> { })
                .addNext(c -> { })
                .build();
        var other = JConomyConfigMigrationSequence.builder("other.config-version")
                .addNext(c -> { })
                .build();

        new StartupConfigMigrator(List.of(mysql, other)).migrate(config);

        assertEquals(2, config.getInt(MYSQL_VERSION));
        assertEquals(1, config.getInt("other.config-version"));
    }

    @Test
    void migrate_rejects_a_save_from_inside_a_migration() {
        var config = new MemoryConfiguration();
        var sequence = JConomyConfigMigrationSequence.builder(MYSQL_VERSION)
                .addNext(c -> c.save())
                .build();

        var thrown = assertThrows(IllegalStateException.class,
                () -> new StartupConfigMigrator(List.of(sequence)).migrate(config));

        assertTrue(thrown.getMessage().contains("JConomy saves config.yml after all config migrations"));
    }

    @Test
    void migrate_propagates_a_failing_migration_without_advancing_its_version() {
        var config = new MemoryConfiguration();
        var failure = new IllegalStateException("broken");
        var sequence = JConomyConfigMigrationSequence.builder(MYSQL_VERSION)
                .addNext(c -> { })
                .addNext(c -> { throw failure; })
                .build();

        var thrown = assertThrows(IllegalStateException.class,
                () -> new StartupConfigMigrator(List.of(sequence)).migrate(config));

        assertSame(failure, thrown);
        assertEquals(1, config.getInt(MYSQL_VERSION));
    }
}
