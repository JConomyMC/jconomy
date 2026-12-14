package org.jconomy.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import org.jconomy.config.economy.YamlEconomyConfig;
import org.jconomy.presentation.DefaultCurrencyFormatter;
import org.jconomy.presentation.DefaultNumberFormatter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.jellyrekt.storage.configuration.file.yaml.StringYamlConfigurationProvider;

class ShippedConfigFormattingTests {

    @Test
    void gold_uses_default_grouping_with_its_own_fractional_places() throws IOException {
        var formatter = new DefaultNumberFormatter(shippedEconomyConfig());

        var result = formatter.format(new BigDecimal("1234567.891"), "gold");

        assertEquals("1,234,568", result.formattedNumber());
    }

    @ParameterizedTest
    @CsvSource({ "1, &6ɢᴏʟᴅ ᴄᴏɪɴ", "2, &6ɢᴏʟᴅ ᴄᴏɪɴs" })
    void gold_uses_singular_name_for_one_and_plural_otherwise(BigDecimal amount, String expectedDisplayName)
            throws IOException {
        var economyConfig = shippedEconomyConfig();
        var formatter = new DefaultCurrencyFormatter(economyConfig, new DefaultNumberFormatter(economyConfig));

        var formatted = formatter.format(amount, "gold");

        assertTrue(formatted.endsWith(" " + expectedDisplayName), formatted);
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
