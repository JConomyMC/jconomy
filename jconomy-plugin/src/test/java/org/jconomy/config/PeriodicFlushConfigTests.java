package org.jconomy.config;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class PeriodicFlushConfigTests {

    private static final String NO_PERIODIC_FLUSH_SETTINGS = "cache: {}";

    private static CacheConfig.PeriodicFlushConfig configWith(String yaml) {
        return new CacheConfig(YamlConfigFixture.jconomyConfig(yaml)).getPeriodicFlushConfig();
    }

    private static CacheConfig.PeriodicFlushConfig configWithPeriodicFlush(String settings) {
        return configWith("""
                cache:
                  periodic-flush:
                %s""".formatted(settings.indent(4)));
    }

    @Test
    void isEnabled_reads_enabled_from_config() {
        assertFalse(configWithPeriodicFlush("enabled: false").isEnabled());
    }

    @Test
    void isEnabled_returns_true_by_default() {
        assertTrue(configWith(NO_PERIODIC_FLUSH_SETTINGS).isEnabled());
    }

    @Test
    void getIntervalTicks_reads_interval_ticks_from_config() {
        assertEquals(600, configWithPeriodicFlush("interval-ticks: 600").getIntervalTicks());
    }

    @Test
    void getIntervalTicks_returns_default_when_key_absent() {
        assertEquals(1200, configWith(NO_PERIODIC_FLUSH_SETTINGS).getIntervalTicks());
    }

    @Test
    void getShutdownTimeout_reads_shutdown_timeout_seconds_from_config() {
        assertEquals(Duration.ofSeconds(5),
                configWithPeriodicFlush("shutdown-timeout-seconds: 5").getShutdownTimeout());
    }

    @Test
    void getShutdownTimeout_returns_default_when_key_absent() {
        assertEquals(Duration.ofSeconds(30), configWith(NO_PERIODIC_FLUSH_SETTINGS).getShutdownTimeout());
    }

    @Test
    void getShutdownTimeout_treats_negative_seconds_as_zero() {
        assertEquals(Duration.ZERO, configWithPeriodicFlush("shutdown-timeout-seconds: -5").getShutdownTimeout());
    }
}
