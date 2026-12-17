package org.jconomy.config.migrations;

import org.bukkit.configuration.Configuration;

import com.jellyrekt.configuration.migration.ConfigMigrator;

public class StartupConfigMigrator {

    public void migrate(Configuration config) {
        ConfigMigrator.builder("config-version")
                .addNext(new ConfigMigrationV1())
                .build()
                .migrate(config);
    }
}
