package org.jconomy.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import org.jconomy.config.YamlConfigFixture;

public class DefaultNumberFormatterTests {

    record TestCase(
            BigDecimal input,
            int groupSize,
            String groupSeparator,
            int decimalPlaces,
            boolean rounding,
            String decimalSeparator,
            String expectedFormatted,
            boolean expectedSingular,
            boolean expectedNegative) {
    }

    static Stream<TestCase> numberFormattingCases() {
        return Stream.of(
                new TestCase(BigDecimal.valueOf(1234.56), 0, ",", 0, true, ".", "1235", false, false),
                new TestCase(BigDecimal.valueOf(-1234.56), 0, ",", 0, true, ".", "1235", false, true),
                new TestCase(BigDecimal.valueOf(12.3), 0, ",", 4, false, ".", "12.3000", false, false),
                new TestCase(BigDecimal.valueOf(-5.6), 0, ",", 3, false, ".", "5.600", false, true),
                new TestCase(BigDecimal.valueOf(1234567.891), 3, ",", 2, true, ".", "1,234,567.89", false, false),
                new TestCase(BigDecimal.valueOf(-98765.4321), 3, ",", 1, true, ".", "98,765.4", false, true),
                new TestCase(BigDecimal.ZERO, 3, ",", 2, true, ".", "0.00", false, false),
                new TestCase(BigDecimal.valueOf(1.5), 0, ",", 0, true, ".", "2", false, false),
                new TestCase(BigDecimal.valueOf(1.5), 0, ",", 0, false, ".", "1", true, false),
                new TestCase(BigDecimal.valueOf(-1.5), 0, ",", 0, true, ".", "2", false, true),
                new TestCase(BigDecimal.valueOf(-1.5), 0, ",", 0, false, ".", "1", true, true),
                new TestCase(BigDecimal.valueOf(1.4), 0, ",", 0, true, ".", "1", true, false));
    }

    @ParameterizedTest
    @MethodSource("numberFormattingCases")
    void testNumberFormatting(TestCase tc) {
        var formatter = formatterFor(tc);

        NumberFormatResult result = formatter.format(tc.input, "gold");

        assertEquals(tc.expectedFormatted, result.formattedNumber(), "Formatted string mismatch");
        assertEquals(tc.expectedSingular, result.isSingular(), "Singular flag mismatch");
        assertEquals(tc.expectedNegative, result.isNegative(), "Negative flag mismatch");
    }

    @Test
    void format_rejects_an_unconfigured_currency() {
        var formatter = formatterFor(numberFormattingCases().findFirst().orElseThrow());

        var thrown = assertThrows(IllegalArgumentException.class, () -> formatter.format(BigDecimal.ONE, "silver"));

        assertEquals("Unknown currency: silver", thrown.getMessage());
    }

    private static DefaultNumberFormatter formatterFor(TestCase tc) {
        var config = YamlConfigFixture.economyConfig("""
                default-currency: gold
                currencies:
                  gold:
                    display-name-singular: Gold
                    number-formatter:
                      grouping:
                        group-size: %d
                        separator: '%s'
                      fractional:
                        places: %d
                        round: %b
                        separator: '%s'
                """.formatted(tc.groupSize, tc.groupSeparator, tc.decimalPlaces, tc.rounding, tc.decimalSeparator));
        return new DefaultNumberFormatter(config);
    }
}
