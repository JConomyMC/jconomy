package org.jconomy.extension.testing;

import com.jellyrekt.integrationharness.TestServer;

import java.nio.file.Path;
import java.util.Objects;

/**
 * A Spigot server running JConomy in Docker, for integration tests of JConomy and its extensions.
 *
 * <p>Each server gets a fresh workspace under the run root ({@code -Dharness.integration.runRoot},
 * default {@code target/integration-runs}). The Spigot jar and pinned plugins are cached under the cache root
 * ({@code -Djellyrekt.test.cache}, {@code JELLYREKT_TEST_CACHE}, default {@code ~/.jellyrekt/test-cache}).
 * Docker must be running.
 *
 * <pre>{@code
 * JConomyTestServer server = JConomyTestServer.builder("my-test")
 *         .jconomyJar(jconomyJar)
 *         .knownPlayers("Alice")
 *         .start();
 * try {
 *     server.execute("jconomy account create Alice");
 * } finally {
 *     server.stop();
 * }
 * // assert on files under server.pluginDataFolder()
 * server.deleteWorkspace();
 * }</pre>
 */
public final class JConomyTestServer {

    private static final String JCONOMY_PLUGIN = "JConomy";
    private static final String VAULT_PLUGIN = "VaultUnlocked";
    private static final String EXTENSIONS_DIRECTORY = JCONOMY_PLUGIN + "/extensions/";
    private static final String CONFIG_FILE = JCONOMY_PLUGIN + "/config.yml";

    private final TestServer server;

    private JConomyTestServer(TestServer server) {
        this.server = server;
    }

    /**
     * Starts describing a server.
     *
     * @param testId names the server's workspace directory; an existing workspace with this name is replaced
     * @return a builder for the server
     */
    public static Builder builder(String testId) {
        return new Builder(testId);
    }

    /**
     * Runs a console command on the server over RCON.
     *
     * @param command the command, without a leading slash
     * @return the command's output
     * @throws IllegalStateException if the command could not be delivered
     */
    public String execute(String command) {
        return server.execute(command);
    }

    /**
     * Returns JConomy's data folder in the server's workspace, {@code plugins/JConomy}.
     * Read files in it after {@link #stop()}, so that JConomy has written everything.
     *
     * @return the data folder
     */
    public Path pluginDataFolder() {
        return server.pluginDataFolder(JCONOMY_PLUGIN);
    }

    /**
     * Stops the server gracefully and removes its container. The workspace stays until {@link #deleteWorkspace()}.
     */
    public void stop() {
        server.stop();
    }

    /**
     * Deletes the server's workspace, unless {@code -Dharness.integration.keepRuns=true} is set.
     * Call it only after the test's assertions passed, so that a failed run's workspace is kept for inspection.
     */
    public void deleteWorkspace() {
        server.deleteWorkspace();
    }

    /**
     * Describes a {@link JConomyTestServer} to start.
     */
    public static final class Builder {

        private final TestServer.Builder builder;

        private Builder(String testId) {
            this.builder = TestServer.builder(Objects.requireNonNull(testId, "testId")).plugins(VAULT_PLUGIN);
        }

        /**
         * Sets the JConomy plugin jar to install. Required.
         *
         * @param jconomyJar path to the JConomy jar
         * @return this builder
         */
        public Builder jconomyJar(Path jconomyJar) {
            builder.pluginJar(Objects.requireNonNull(jconomyJar, "jconomyJar"));
            return this;
        }

        /**
         * Sets the players the server knows as having joined before, so that commands can resolve them by name.
         *
         * @param knownPlayers player names
         * @return this builder
         */
        public Builder knownPlayers(String... knownPlayers) {
            builder.knownPlayers(knownPlayers);
            return this;
        }

        /**
         * Sets the JConomy extension jars to install into {@code plugins/JConomy/extensions/}, where JConomy
         * loads them at startup.
         *
         * @param extensionJars paths to the extension jars
         * @return this builder
         */
        public Builder extensionJars(Path... extensionJars) {
            for (Path extensionJar : extensionJars) {
                builder.copyFile(extensionJar, EXTENSIONS_DIRECTORY + extensionJar.getFileName());
            }
            return this;
        }

        /**
         * Sets the content of JConomy's {@code config.yml} before the server starts, for example an extension's
         * settings. Keys left out keep JConomy's defaults. Without this, JConomy writes its default config.
         *
         * @param yaml the YAML to write to {@code plugins/JConomy/config.yml}
         * @return this builder
         */
        public Builder jconomyConfig(String yaml) {
            builder.seedFile(CONFIG_FILE, yaml);
            return this;
        }

        /**
         * Runs the server's container on a Docker network the test created, so that JConomy and its extensions
         * reach the test's other containers on that network by their network aliases, for example a database.
         * The server keeps publishing RCON to the host.
         *
         * @param dockerNetwork the network's name or id, for example a Testcontainers {@code Network}'s
         *                      {@code getId()}
         * @return this builder
         */
        public Builder dockerNetwork(String dockerNetwork) {
            builder.dockerNetwork(dockerNetwork);
            return this;
        }

        /**
         * Prepares the workspace, starts the server with VaultUnlocked and JConomy installed, and waits until
         * it accepts commands. The first start for a Spigot version builds Spigot with BuildTools, which can take
         * many minutes.
         *
         * @return the running server
         * @throws IllegalStateException if the JConomy jar or an extension jar is missing, Docker is unavailable,
         *                               or the server does not start
         */
        public JConomyTestServer start() {
            return new JConomyTestServer(builder.start());
        }
    }
}
