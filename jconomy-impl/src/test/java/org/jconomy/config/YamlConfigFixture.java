package org.jconomy.config;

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
}
