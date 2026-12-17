package org.jconomy.impl.bootstrap;

import org.bukkit.plugin.java.JavaPlugin;
import org.jconomy.dependencyinjection.JConomyServiceRegistrar;
import org.jconomy.storage.SqlConnectionFactory;
import org.jconomy.storage.SqliteConnectionFactory;
import org.jconomy.storage.SqliteMigrator;
import org.jconomy.storage.SqliteStorageMigration;
import org.jconomy.accounts.AccountRepository;
import org.jconomy.balances.BalanceRepository;
import org.jconomy.accounts.SqliteAccountRepository;
import org.jconomy.balances.SqliteBalanceRepository;
import org.jconomy.FeatureToggles;
import org.jconomy.config.DefaultFeatureToggles;
import org.jconomy.config.DefaultVaultLegacyAdapterConfig;
import org.jconomy.config.VaultLegacyAdapterConfig;
import org.jconomy.config.economy.EconomyConfig;
import org.jconomy.config.economy.YamlEconomyConfig;
import org.jconomy.presentation.CurrencyFormatter;
import org.jconomy.presentation.DefaultCurrencyFormatter;
import org.jconomy.presentation.DefaultNumberFormatter;
import org.jconomy.presentation.NumberFormatter;

public final class JConomyImplRegistrar {

    private JConomyImplRegistrar() {
    }

    public static void registerServices(JConomyServiceRegistrar builder) {
        if (builder == null) {
            throw new IllegalArgumentException("builder cannot be null");
        }

        builder.addSingleton(AccountRepository.class, SqliteAccountRepository.class);
        builder.addSingleton(BalanceRepository.class, SqliteBalanceRepository.class);
        builder.addSingletonFactory(SqlConnectionFactory.class, sp -> new SqliteConnectionFactory(
                sp.getRequiredService(JavaPlugin.class).getDataFolder().toPath().resolve("jconomy.db")));
        builder.addSingleton(SqliteMigrator.class);
        builder.addSingleton(SqliteStorageMigration.class);
        builder.addSingleton(FeatureToggles.class, DefaultFeatureToggles.class);
        builder.addSingleton(VaultLegacyAdapterConfig.class, DefaultVaultLegacyAdapterConfig.class);
        builder.addSingleton(EconomyConfig.class, YamlEconomyConfig.class);
        builder.addSingleton(NumberFormatter.class, DefaultNumberFormatter.class);
        builder.addSingleton(CurrencyFormatter.class, DefaultCurrencyFormatter.class);
    }
}
