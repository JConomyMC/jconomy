package org.jconomy.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;

import org.bukkit.configuration.MemoryConfiguration;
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

    @Test
    void set_stores_a_value_that_readers_see() {
        var config = YamlConfigFixture.jconomyConfig("default-currency: gold");

        config.set("storage.mysql.host", "db");

        assertEquals("db", config.getString("storage.mysql.host"));
    }

    @Test
    void set_through_an_existing_section_is_seen_from_the_root() {
        var config = YamlConfigFixture.jconomyConfig("""
                storage:
                  mysql:
                    port: 3306
                """);

        config.getSection("storage.mysql").set("host", "db");

        assertEquals("db", config.getString("storage.mysql.host"));
    }

    @Test
    void set_through_an_absent_section_is_seen_from_the_root() {
        var config = YamlConfigFixture.jconomyConfig("default-currency: gold");

        config.getSection("storage.mysql").set("host", "db");

        assertEquals("db", config.getString("storage.mysql.host"));
    }

    @Test
    void reading_an_absent_section_does_not_create_it() {
        var config = YamlConfigFixture.jconomyConfig("default-currency: gold");

        config.getSection("storage.mysql").getString("host");

        assertFalse(config.contains("storage"));
    }

    @Test
    void save_runs_the_save_action() {
        var saves = new AtomicInteger();
        var config = new DefaultJConomyConfig(MemoryConfiguration::new, saves::incrementAndGet);

        config.save();

        assertEquals(1, saves.get());
    }

    @Test
    void save_through_a_section_runs_the_save_action() {
        var saves = new AtomicInteger();
        var config = new DefaultJConomyConfig(MemoryConfiguration::new, saves::incrementAndGet);

        config.getSection("storage.mysql").save();

        assertEquals(1, saves.get());
    }

    @Test
    void set_with_null_removes_the_key() {
        var config = YamlConfigFixture.jconomyConfig("default-currency: gold");

        config.set("default-currency", null);

        assertFalse(config.isSet("default-currency"));
    }
}
