package org.jconomy.config.migrations;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.configuration.MemoryConfiguration;
import org.junit.jupiter.api.Test;

class StartupConfigMigratorTests {

    @Test
    void migrate_applies_jconomy_migrations_and_records_their_version() {
        var config = new MemoryConfiguration();

        new StartupConfigMigrator().migrate(config);

        assertEquals(1, config.getInt("config-version"));
        assertEquals(10000, config.getInt("cache.lru-limit"));
    }
}
