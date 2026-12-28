package org.jconomy.config.migration;

import java.util.ArrayList;
import java.util.List;

/**
 * An extension's ordered config migrations, and the config key that records how many
 * of them have been applied.
 * <p>
 * Config migration is opt-in. An extension that owns config keys registers one sequence
 * in {@link org.jconomy.JConomyExtension#configureServices}:
 * </p>
 * <pre>{@code
 * builder.addSingleton(JConomyConfigMigrationSequence.class,
 *         JConomyConfigMigrationSequence.builder("storage.mysql.config-version")
 *                 .addNext(config -> config.set("storage.mysql.host", "localhost"))
 *                 .build());
 * }</pre>
 * <p>
 * At startup, after migrating its own keys, JConomy runs every registered sequence in
 * registration order. Each migration runs once: its position in the sequence, starting
 * at 1, is stored under the version path after it succeeds, and later startups skip it.
 * The version path must be a key the extension owns. If a migration throws, or the stored
 * version is higher than the number of migrations, as after a downgrade, JConomy disables
 * itself without saving {@code config.yml}.
 * </p>
 */
public final class JConomyConfigMigrationSequence {

    private final String versionPath;
    private final List<JConomyConfigMigration> migrations;

    private JConomyConfigMigrationSequence(String versionPath, List<JConomyConfigMigration> migrations) {
        this.versionPath = versionPath;
        this.migrations = List.copyOf(migrations);
    }

    /**
     * Starts a sequence whose progress is stored under {@code versionPath}.
     *
     * @param versionPath the config key that records the last migration applied
     * @return a builder for the sequence
     * @throws IllegalArgumentException if {@code versionPath} is null or blank
     */
    public static Builder builder(String versionPath) {
        if (versionPath == null || versionPath.isBlank()) {
            throw new IllegalArgumentException("versionPath must not be blank");
        }
        return new Builder(versionPath);
    }

    /**
     * @return the config key that records the last migration applied
     */
    public String versionPath() {
        return versionPath;
    }

    /**
     * @return the migrations in the order they run
     */
    public List<JConomyConfigMigration> migrations() {
        return migrations;
    }

    /**
     * Builds a {@link JConomyConfigMigrationSequence}.
     */
    public static final class Builder {

        private final String versionPath;
        private final List<JConomyConfigMigration> migrations = new ArrayList<>();

        private Builder(String versionPath) {
            this.versionPath = versionPath;
        }

        /**
         * Adds the next migration. Never remove or reorder migrations once released:
         * the stored version refers to their positions.
         *
         * @param migration the migration to run after the ones already added
         * @return this builder
         */
        public Builder addNext(JConomyConfigMigration migration) {
            migrations.add(migration);
            return this;
        }

        /**
         * @return the sequence
         */
        public JConomyConfigMigrationSequence build() {
            return new JConomyConfigMigrationSequence(versionPath, migrations);
        }
    }
}
