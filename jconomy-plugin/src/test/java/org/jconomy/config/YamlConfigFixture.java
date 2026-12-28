package org.jconomy.config;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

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

    public static String shippedConfigYaml() {
        try (var stream = YamlConfigFixture.class.getClassLoader().getResourceAsStream("config.yml")) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
