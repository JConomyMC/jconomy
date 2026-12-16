package org.jconomy.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShippedConfigDefaultWorldTests {

    private static final String SHIPPED_DEFAULT_WORLD = "default-world: world";

    @Test
    void the_shipped_default_world_key_sets_the_default_world() {
        var shipped = YamlConfigFixture.shippedConfigYaml();
        var customized = shipped.replace(SHIPPED_DEFAULT_WORLD, "default-world: survival");

        assertEquals("survival", YamlConfigFixture.economyConfig(customized).getDefaultWorldName());
    }
}
