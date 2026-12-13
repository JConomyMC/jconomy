package org.jconomy.config;

import java.time.Duration;

public class DefaultCacheConfig implements CacheConfig {
    private final JConomyConfig config;
    private final PeriodicFlushConfig periodicFlushConfig;

    public DefaultCacheConfig(JConomyConfig config) {
        this.config = config;
        periodicFlushConfig = new DefaultPeriodicFlushConfig(config);
    }

    @Override
    public PeriodicFlushConfig getPeriodicFlushConfig() {
        return new DefaultPeriodicFlushConfig(config);
    }

    @Override
    public int getLruLimit() {
        return config.getSection("cache").getInt("lru-limit", 10000);
    }

    @Override
    public boolean isWarmOnJoinEnabled() {
        return config.getSection("cache").getBoolean("warm-on-join", true);
    }

    @Override
    public boolean isWarmOnTeleportEnabled() {
        return config.getSection("cache").getBoolean("warm-on-teleport", true);
    }

    public class DefaultPeriodicFlushConfig implements PeriodicFlushConfig {
        private static final String SECTION = "cache.periodic-flush.";

        private final JConomyConfig config;

        public DefaultPeriodicFlushConfig(JConomyConfig config) {
            this.config = config;
        }

        @Override
        public boolean isEnabled() {
            return config.getBoolean(SECTION + "enabled", true);
        }

        @Override
        public int getIntervalTicks() {
            return config.getInt(SECTION + "interval-ticks", 1200);
        }

        @Override
        public Duration getShutdownTimeout() {
            int seconds = config.getInt(SECTION + "shutdown-timeout-seconds", 30);
            return Duration.ofSeconds(Math.max(0, seconds));
        }
    }
}
