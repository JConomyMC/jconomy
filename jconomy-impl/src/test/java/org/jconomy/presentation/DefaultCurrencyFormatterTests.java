package org.jconomy.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import org.jconomy.config.YamlConfigFixture;

class DefaultCurrencyFormatterTests {

    @Test
    void format_substitutes_sign_with_empty_string_for_positive_amount() {
        assertEquals("100", formatterWithFormatString("%sign%100").format(new BigDecimal("100"), "gold"));
    }

    @Test
    void format_substitutes_sign_with_dash_for_negative_amount() {
        assertEquals("-50", formatterWithFormatString("%sign%%amount_raw%").format(new BigDecimal("-50"), "gold"));
    }

    @Test
    void format_substitutes_symbol_placeholder() {
        assertEquals("G", formatterWithFormatString("%symbol%").format(BigDecimal.ONE, "gold"));
    }

    @Test
    void format_substitutes_amount_raw_with_absolute_value() {
        assertEquals("42.5", formatterWithFormatString("%amount_raw%").format(new BigDecimal("-42.5"), "gold"));
    }

    @Test
    void format_substitutes_amount_formatted_placeholder() {
        assertEquals("1,000", formatterWithFormatString("%amount_formatted%").format(new BigDecimal("1000"), "gold"));
    }

    @Test
    void format_uses_singular_display_name_when_amount_is_one() {
        assertEquals("Gold", formatterWithFormatString("%display_name%").format(BigDecimal.ONE, "gold"));
    }

    @Test
    void format_uses_plural_display_name_when_amount_is_not_one() {
        assertEquals("Golds", formatterWithFormatString("%display_name%").format(new BigDecimal("5"), "gold"));
    }

    @Test
    void format_rejects_an_unconfigured_currency() {
        var formatter = formatterWithFormatString("%amount_raw%");

        var thrown = assertThrows(IllegalArgumentException.class, () -> formatter.format(BigDecimal.ONE, "silver"));

        assertEquals("Unknown currency: silver", thrown.getMessage());
    }

    private static DefaultCurrencyFormatter formatterWithFormatString(String formatString) {
        var config = YamlConfigFixture.economyConfig("""
                default-currency: gold
                default-number-formatter:
                  fractional:
                    places: 0
                currencies:
                  gold:
                    display-name-singular: Gold
                    display-name-plural: Golds
                    symbol: G
                    format-string: '%s'
                """.formatted(formatString));
        return new DefaultCurrencyFormatter(config, new DefaultNumberFormatter(config));
    }
}
