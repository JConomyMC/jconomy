package org.jconomy.config;

import java.time.Duration;

public interface CacheConfig {
    int getLruLimit();

    boolean isWarmOnJoinEnabled();

    boolean isWarmOnTeleportEnabled();

    PeriodicFlushConfig getPeriodicFlushConfig();

    public interface PeriodicFlushConfig {
        boolean isEnabled();
        int getIntervalTicks();
        Duration getShutdownTimeout();
    }
}
