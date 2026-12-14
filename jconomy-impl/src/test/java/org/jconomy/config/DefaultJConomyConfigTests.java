package org.jconomy.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DefaultJConomyConfigTests {

    @Test
    void getSection_reads_defaults_when_section_is_absent() {
        var section = YamlConfigFixture.jconomyConfig("default-currency: gold").getSection("cache");

        assertEquals(10000, section.getInt("lru-limit", 10000));
        assertTrue(section.getBoolean("warm-on-join", true));
        assertFalse(section.isSet("lru-limit"));
    }

    @Test
    void getSection_reads_values_of_a_configured_section() {
        var section = YamlConfigFixture.jconomyConfig("""
                cache:
                  lru-limit: 500
                """).getSection("cache");

        assertEquals(500, section.getInt("lru-limit", 10000));
    }
}
