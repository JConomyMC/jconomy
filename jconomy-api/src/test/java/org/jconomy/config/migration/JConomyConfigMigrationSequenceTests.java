package org.jconomy.config.migration;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

class JConomyConfigMigrationSequenceTests {

    @Test
    void build_keeps_the_version_path_and_migrations_in_the_order_added() {
        JConomyConfigMigration first = config -> { };
        JConomyConfigMigration second = config -> { };

        var sequence = JConomyConfigMigrationSequence.builder("storage.mysql.config-version")
                .addNext(first)
                .addNext(second)
                .build();

        assertEquals("storage.mysql.config-version", sequence.versionPath());
        assertEquals(List.of(first, second), sequence.migrations());
    }

    @Test
    void builder_rejects_a_null_version_path() {
        assertThrows(IllegalArgumentException.class, () -> JConomyConfigMigrationSequence.builder(null));
    }

    @Test
    void builder_rejects_a_blank_version_path() {
        assertThrows(IllegalArgumentException.class, () -> JConomyConfigMigrationSequence.builder(" "));
    }

    @Test
    void migrations_cannot_be_changed_after_build() {
        var sequence = JConomyConfigMigrationSequence.builder("storage.mysql.config-version").build();

        assertThrows(UnsupportedOperationException.class, () -> sequence.migrations().add(config -> { }));
    }
}
