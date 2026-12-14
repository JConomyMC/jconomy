package org.jconomy.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import org.jconomy.config.economy.YamlEconomyConfig;
import org.jconomy.presentation.DefaultNumberFormatter;
import org.junit.jupiter.api.Test;

import com.jellyrekt.storage.configuration.file.yaml.StringYamlConfigurationProvider;

class ShippedConfigFormattingTests {

    @Test
    void gold_uses_default_grouping_with_its_own_fractional_places() throws IOException {
        var formatter = new DefaultNumberFormatter(shippedEconomyConfig());

        var result = formatter.format(new BigDecimal("1234567.891"), "gold");

        assertEquals("1,234,568", result.formattedNumber());
    }

    private static YamlEconomyConfig shippedEconomyConfig() throws IOException {
        var provider = new StringYamlConfigurationProvider(readShippedConfig());
        return new YamlEconomyConfig(new DefaultJConomyConfig(provider::getFileConfiguration));
    }

    private static String readShippedConfig() throws IOException {
        try (var stream = ShippedConfigFormattingTests.class.getClassLoader().getResourceAsStream("config.yml")) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
