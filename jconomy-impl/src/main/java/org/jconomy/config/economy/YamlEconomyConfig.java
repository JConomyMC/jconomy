package org.jconomy.config.economy;

import java.util.Optional;
import java.util.Set;

import org.jconomy.config.JConomyConfig;

public class YamlEconomyConfig implements EconomyConfig {
    private final JConomyConfig config;

    public YamlEconomyConfig(JConomyConfig config) {
        this.config = config;
    }

    @Override
    public String getDefaultCurrency() {
        return config.getString("default-currency");
    }

    @Override
    public String getDefaultWorldName() {
        return config.getString("default-world-name", "world");
    }

    @Override
    public NumberFormatterOptions getDefaultNumberFormatterOptions() {
        var key = "default-number-formatter";
        if (config.isSet(key)) {
            return new YamlNumberFormatterOptions(config.getSection(key), BuiltInNumberFormatterOptions.INSTANCE);
        }
        return BuiltInNumberFormatterOptions.INSTANCE;
    }

    @Override
    public Set<String> getAllCurrencyNames() {
        return config.getSection("currencies").getKeys(false);
    }

    @Override
    public Optional<CurrencyOptions> getCurrencyOptions(String currencyName) {
        var key = "currencies." + currencyName;
        if (config.isSet(key)) {
            var isDefaultCurrency = currencyName.equals(getDefaultCurrency());
            return Optional.of(new YamlCurrencyOptions(config.getSection(key), getDefaultNumberFormatterOptions(), isDefaultCurrency));
        }
        return Optional.empty();
    }

    private static final class BuiltInNumberFormatterOptions implements NumberFormatterOptions {
        private static final BuiltInNumberFormatterOptions INSTANCE = new BuiltInNumberFormatterOptions();

        private static final GroupingOptions GROUPING = new GroupingOptions() {
            @Override
            public int getGroupSize() {
                return 3;
            }

            @Override
            public String getGroupSeparator() {
                return ",";
            }
        };

        private static final FractionalOptions FRACTIONAL = new FractionalOptions() {
            @Override
            public boolean isRoundingEnabled() {
                return true;
            }

            @Override
            public int getPlaces() {
                return 2;
            }

            @Override
            public String getSeparator() {
                return ".";
            }
        };

        @Override
        public GroupingOptions getGroupingOptions() {
            return GROUPING;
        }

        @Override
        public FractionalOptions getFractionalOptions() {
            return FRACTIONAL;
        }
    }

    public class YamlNumberFormatterOptions implements NumberFormatterOptions {
        private final JConomyConfig config;
        private final NumberFormatterOptions defaults;

        public YamlNumberFormatterOptions(JConomyConfig config, NumberFormatterOptions defaults) {
            this.config = config;
            this.defaults = defaults;
        }

        @Override
        public GroupingOptions getGroupingOptions() {
            var key = "grouping";
            if (config.isSet(key)) {
                return new YamlGroupingOptions(config.getSection(key), defaults.getGroupingOptions());
            }
            return defaults.getGroupingOptions();
        }

        @Override
        public FractionalOptions getFractionalOptions() {
            var key = "fractional";
            if (config.isSet(key)) {
                return new YamlFractionalOptions(config.getSection(key), defaults.getFractionalOptions());
            }
            return defaults.getFractionalOptions();
        }

        public class YamlGroupingOptions implements GroupingOptions {
            private final JConomyConfig config;
            private final GroupingOptions defaults;

            public YamlGroupingOptions(JConomyConfig config, GroupingOptions defaults) {
                this.config = config;
                this.defaults = defaults;
            }

            @Override
            public int getGroupSize() {
                return config.getInt("group-size", defaults.getGroupSize());
            }

            @Override
            public String getGroupSeparator() {
                return config.getString("separator", defaults.getGroupSeparator());
            }
        }

        public class YamlFractionalOptions implements FractionalOptions {
            private final JConomyConfig config;
            private final FractionalOptions defaults;

            public YamlFractionalOptions(JConomyConfig config, FractionalOptions defaults) {
                this.config = config;
                this.defaults = defaults;
            }

            @Override
            public boolean isRoundingEnabled() {
                return config.getBoolean("round", defaults.isRoundingEnabled());
            }

            @Override
            public int getPlaces() {
                return config.getInt("places", defaults.getPlaces());
            }

            @Override
            public String getSeparator() {
                return config.getString("separator", defaults.getSeparator());
            }
        }
    }

    public class YamlCurrencyOptions implements CurrencyOptions {
        private final JConomyConfig config;
        private final NumberFormatterOptions defaultNumberFormatterOptions;
        private final boolean defaultWarmOnJoinEnabled;

        public YamlCurrencyOptions(
            JConomyConfig config,
            NumberFormatterOptions defaultNumberFormatterOptions,
            boolean defaultWarmOnJoinEnabled
        )
        {
            this.config = config;
            this.defaultNumberFormatterOptions = defaultNumberFormatterOptions;
            this.defaultWarmOnJoinEnabled = defaultWarmOnJoinEnabled;
        }

        @Override
        public String getDisplayNameSingular() {
            return config.getString(
                "display-name-singular",
                config.getString("display-name-plural")
            );
        }

        @Override
        public String getDisplayNamePlural() {
            return config.getString(
                "display-name-plural",
                config.getString("display-name-singular")
            );
        }

        @Override
        public String getSymbol() {
            return config.getString("symbol");
        }

        @Override
        public String getFormatString() {
            return config.getString("format-string");
        }

        @Override
        public NumberFormatterOptions getNumberFormatterOptions() {
            var key = "number-formatter";
            if (config.isSet(key)) {
                return new YamlNumberFormatterOptions(config.getSection(key), defaultNumberFormatterOptions);
            }
            return defaultNumberFormatterOptions;
        }

        @Override
        public CurrencyCacheOptions getCacheOptions() {
            return new YamlCurrencyCacheOptions(config, defaultWarmOnJoinEnabled);
        }

        public class YamlCurrencyCacheOptions implements CurrencyCacheOptions {
            private final JConomyConfig config;
            private final boolean defaultWarmOnJoinEnabled;

            public YamlCurrencyCacheOptions(JConomyConfig config, boolean defaultWarmOnJoinEnabled) {
                this.config = config;
                this.defaultWarmOnJoinEnabled = defaultWarmOnJoinEnabled;
            }

            @Override
            public boolean isWarmOnJoinEnabled() {
                return config.getBoolean("cache.warm-on-join", defaultWarmOnJoinEnabled);
            }

            @Override
            public boolean isWarmOnTeleportEnabled() {
                return config.getBoolean("cache.warm-on-teleport", false);
            }
        }

    }
}