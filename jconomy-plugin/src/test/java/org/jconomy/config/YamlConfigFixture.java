package org.jconomy.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import org.jconomy.config.economy.YamlEconomyConfig;

import com.jellyrekt.storage.configuration.file.yaml.StringYamlConfigurationProvider;

public final class YamlConfigFixture {

    private YamlConfigFixture() {
    }

    public static JConomyConfig jconomyConfig(String yaml) {
        var provider = new StringYamlConfigurationProvider(yaml);
        return new DefaultJConomyConfig(provider::getFileConfiguration, () -> { });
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
