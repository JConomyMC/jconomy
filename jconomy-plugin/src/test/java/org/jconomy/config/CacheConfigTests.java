package org.jconomy.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CacheConfigTests {

    private static CacheConfig configWith(String yaml) {
        return new CacheConfig(YamlConfigFixture.jconomyConfig(yaml));
    }

    @Test
    void getLruLimit_reads_from_cache_section() {
        var config = configWith("""
                cache:
                  lru-limit: 500
                """);

        assertEquals(500, config.getLruLimit());
    }

    @Test
    void getLruLimit_returns_default_when_key_absent() {
        var config = configWith("""
                cache:
                  warm-on-join: true
                """);

        assertEquals(10000, config.getLruLimit());
    }

    @Test
    void isWarmOnJoinEnabled_reads_from_cache_section() {
        var config = configWith("""
                cache:
                  warm-on-join: false
                """);

        assertFalse(config.isWarmOnJoinEnabled());
    }

    @Test
    void isWarmOnJoinEnabled_returns_true_by_default() {
        var config = configWith("""
                cache:
                  lru-limit: 500
                """);

        assertTrue(config.isWarmOnJoinEnabled());
    }

    @Test
    void isWarmOnTeleportEnabled_reads_from_cache_section() {
        var config = configWith("""
                cache:
                  warm-on-teleport: false
                """);

        assertFalse(config.isWarmOnTeleportEnabled());
    }

    @Test
    void isWarmOnTeleportEnabled_returns_true_by_default() {
        var config = configWith("""
                cache:
                  lru-limit: 500
                """);

        assertTrue(config.isWarmOnTeleportEnabled());
    }

    @Test
    void settings_fall_back_to_defaults_when_cache_section_absent() {
        var config = configWith("default-currency: gold");

        assertEquals(10000, config.getLruLimit());
        assertTrue(config.isWarmOnJoinEnabled());
        assertTrue(config.isWarmOnTeleportEnabled());
    }
}
