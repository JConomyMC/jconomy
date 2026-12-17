package org.jconomy.config.migrations;

import java.util.List;

import org.bukkit.configuration.Configuration;

import com.jellyrekt.configuration.migration.ConfigMigration;
import com.jellyrekt.configuration.migration.ConfigMigrator;

import org.jconomy.config.DefaultJConomyConfig;
import org.jconomy.config.migration.JConomyConfigMigration;
import org.jconomy.config.migration.JConomyConfigMigrationSequence;

public class StartupConfigMigrator {

    private final List<JConomyConfigMigrationSequence> extensionSequences;

    public StartupConfigMigrator(List<JConomyConfigMigrationSequence> extensionSequences) {
        this.extensionSequences = List.copyOf(extensionSequences);
    }

    public void migrate(Configuration config) {
        ConfigMigrator.builder("config-version")
                .addNext(new ConfigMigrationV1())
                .build()
                .migrate(config);

        for (var sequence : extensionSequences) {
            toConfigMigrator(sequence).migrate(config);
        }
    }

    private static ConfigMigrator toConfigMigrator(JConomyConfigMigrationSequence sequence) {
        var builder = ConfigMigrator.builder(sequence.versionPath());
        sequence.migrations().forEach(migration -> builder.addNext(toConfigMigration(migration)));
        return builder.build();
    }

    private static ConfigMigration toConfigMigration(JConomyConfigMigration migration) {
        return config -> migration.apply(new DefaultJConomyConfig(() -> config, StartupConfigMigrator::rejectSave));
    }

    private static void rejectSave() {
        throw new IllegalStateException(
                "A config migration must not save: JConomy saves config.yml after all config migrations have run.");
    }
}
