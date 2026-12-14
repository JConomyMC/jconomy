package org.jconomy.presentation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;

import org.jconomy.config.economy.EconomyConfig;
import org.jconomy.config.economy.EconomyConfig.NumberFormatterOptions;
import org.jconomy.config.economy.EconomyConfig.NumberFormatterOptions.FractionalOptions;
import org.jconomy.config.economy.EconomyConfig.NumberFormatterOptions.GroupingOptions;

public class DefaultNumberFormatter implements NumberFormatter {
    private final EconomyConfig config;

    public DefaultNumberFormatter(EconomyConfig config) {
        this.config = config;
    }

    @Override
    public NumberFormatResult format(BigDecimal number, String currency) {
        var decimalFormat = getDecimalFormat(currency);
        var rounded = getRounded(number, currency);

        var formattedNumber = decimalFormat.format(rounded.abs());
        var isSingular = BigDecimal.ONE.compareTo(rounded.abs()) == 0;
        var isNegative = number.compareTo(BigDecimal.ZERO) < 0;

        return new NumberFormatResult(formattedNumber, isSingular, isNegative);
    }

    private BigDecimal getRounded(BigDecimal number, String currency) {
        var fractionalOptions = getNumberFormatterOptions(currency).getFractionalOptions();
        int places = Math.max(0, fractionalOptions.getPlaces());

        if (fractionalOptions.isRoundingEnabled()) {
            return number.setScale(places, RoundingMode.HALF_UP);
        } else {
            return number.setScale(places, RoundingMode.DOWN);
        }
    }

    private NumberFormatterOptions getNumberFormatterOptions(String currency) {
        return config.getCurrencyOptions(currency)
                .orElseThrow(() -> new IllegalArgumentException("Unknown currency: " + currency))
                .getNumberFormatterOptions();
    }

    private DecimalFormat getDecimalFormat(String currency) {
        var options = getNumberFormatterOptions(currency);
        var groupingOptions = options.getGroupingOptions();
        var fractionalOptions = options.getFractionalOptions();

        var formatSymbols = getDecimalFormatSymbols(groupingOptions, fractionalOptions);
        var places = fractionalOptions.getPlaces();

        var decimalFormat = new DecimalFormat();

        decimalFormat.setDecimalFormatSymbols(formatSymbols);
        decimalFormat.setGroupingUsed(!groupingOptions.getGroupSeparator().isEmpty() && groupingOptions.getGroupSize() > 0);
        decimalFormat.setGroupingSize(groupingOptions.getGroupSize());
        decimalFormat.setMinimumFractionDigits(places);
        decimalFormat.setMaximumFractionDigits(places);

        return decimalFormat;
    }

    private DecimalFormatSymbols getDecimalFormatSymbols(GroupingOptions groupingOptions, FractionalOptions fractionalOptions) {
        var symbols = new DecimalFormatSymbols();

        var groupingSeparator = groupingOptions.getGroupSeparator();
        if (!groupingSeparator.isEmpty()) {
            symbols.setGroupingSeparator(groupingSeparator.charAt(0));
        }

        var decimalSeparator = fractionalOptions.getSeparator();
        if (!decimalSeparator.isEmpty()) {
            symbols.setDecimalSeparator(decimalSeparator.charAt(0));
        }

        return symbols;
    }

}