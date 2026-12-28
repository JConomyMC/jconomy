package org.jconomy.config;

import java.io.StringReader;

import org.bukkit.configuration.file.YamlConfiguration;

import org.jconomy.config.economy.YamlEconomyConfig;

public final class YamlConfigFixture {

    private YamlConfigFixture() {
    }

    public static JConomyConfig jconomyConfig(String yaml) {
        var configuration = YamlConfiguration.loadConfiguration(new StringReader(yaml));
        return new DefaultJConomyConfig(() -> configuration, () -> { });
    }

    public static YamlEconomyConfig economyConfig(String yaml) {
        return new YamlEconomyConfig(jconomyConfig(yaml));
    }
}
