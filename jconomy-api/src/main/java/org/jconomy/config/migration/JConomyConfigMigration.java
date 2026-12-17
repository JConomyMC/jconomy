package org.jconomy.config.migration;

import org.jconomy.config.JConomyConfig;

/**
 * One step of a {@link JConomyConfigMigrationSequence}.
 * <p>
 * A migration changes the configuration through {@link JConomyConfig#set}. It must not
 * call {@link JConomyConfig#save()}: JConomy saves {@code config.yml} once, after every
 * sequence has run.
 * </p>
 */
@FunctionalInterface
public interface JConomyConfigMigration {

    /**
     * Applies this migration.
     *
     * @param config the configuration being migrated
     */
    void apply(JConomyConfig config);
}
