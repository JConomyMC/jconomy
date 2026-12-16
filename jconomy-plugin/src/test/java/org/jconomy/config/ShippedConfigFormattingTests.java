package org.jconomy.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.jconomy.presentation.DefaultNumberFormatter;
import org.junit.jupiter.api.Test;

class ShippedConfigFormattingTests {

    @Test
    void gold_uses_default_grouping_with_its_own_fractional_places() {
        var formatter = new DefaultNumberFormatter(YamlConfigFixture.economyConfig(YamlConfigFixture.shippedConfigYaml()));

        var result = formatter.format(new BigDecimal("1234567.891"), "gold");

        assertEquals("1,234,568", result.formattedNumber());
    }
}
