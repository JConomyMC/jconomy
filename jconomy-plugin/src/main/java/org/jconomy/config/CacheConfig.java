package org.jconomy.config;

import java.time.Duration;

public class CacheConfig {
    private final JConomyConfig config;

    public CacheConfig(JConomyConfig config) {
        this.config = config;
    }

    public PeriodicFlushConfig getPeriodicFlushConfig() {
        return new PeriodicFlushConfig(config);
    }

    public int getLruLimit() {
        return config.getSection("cache").getInt("lru-limit", 10000);
    }

    public boolean isWarmOnJoinEnabled() {
        return config.getSection("cache").getBoolean("warm-on-join", true);
    }

    public boolean isWarmOnTeleportEnabled() {
        return config.getSection("cache").getBoolean("warm-on-teleport", true);
    }

    public static class PeriodicFlushConfig {
        private static final String SECTION = "cache.periodic-flush.";

        private final JConomyConfig config;

        public PeriodicFlushConfig(JConomyConfig config) {
            this.config = config;
        }

        public boolean isEnabled() {
            return config.getBoolean(SECTION + "enabled", true);
        }

        public int getIntervalTicks() {
            return config.getInt(SECTION + "interval-ticks", 1200);
        }

        public Duration getShutdownTimeout() {
            int seconds = config.getInt(SECTION + "shutdown-timeout-seconds", 30);
            return Duration.ofSeconds(Math.max(0, seconds));
        }
    }
}
