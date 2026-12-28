package org.jconomy;

import static org.mockito.Mockito.mock;

import java.time.Duration;
import java.util.Optional;
import java.util.logging.Logger;

import org.junit.jupiter.api.BeforeEach;

import org.jconomy.accounts.AccountDeleter;
import org.jconomy.accounts.AccountLocks;
import org.jconomy.accounts.CachedAccountRepositoryFixture;
import org.jconomy.accounts.InMemoryAccountRepository;
import org.jconomy.adapters.LegacyEconomyAdapter;
import org.jconomy.adapters.LegacyResponseMapper;
import org.jconomy.adapters.PlayerResolver;
import org.jconomy.balances.DefaultBalanceAccess;
import org.jconomy.balances.InMemoryBalanceRepository;
import org.jconomy.balances.LruBalanceCache;
import org.jconomy.config.CacheConfig;
import org.jconomy.config.YamlConfigFixture;
import org.jconomy.presentation.CurrencyFormatter;
import org.jconomy.vault.AccountLockTests;

import net.milkbowl.vault2.economy.Economy;

class EconomyImpAccountLockTests extends AccountLockTests {

    private Economy economy;

    @BeforeEach
    void setUp() {
        var logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        var config = YamlConfigFixture.economyConfig("""
                default-currency: gold
                default-world: default
                currencies:
                  gold:
                    display-name-singular: Gold
                  silver:
                    display-name-singular: Silver
                """);
        var cacheConfig = new CacheConfig(YamlConfigFixture.jconomyConfig("cache: {lru-limit: 100}"));
        var accountAccess = CachedAccountRepositoryFixture.over(new InMemoryAccountRepository());
        var balanceAccess = new DefaultBalanceAccess(new LruBalanceCache(cacheConfig), new InMemoryBalanceRepository());
        var accountLocks = new AccountLocks(Duration.ofSeconds(2));
        economy = new EconomyImp(mock(PluginContext.class), logger, mock(CurrencyFormatter.class), config,
                accountAccess, balanceAccess, new AccountDeleter(accountAccess, balanceAccess, accountLocks), accountLocks);
    }

    @Override
    protected Economy economy() {
        return economy;
    }

    @Override
    protected Optional<net.milkbowl.vault.economy.Economy> legacyEconomy() {
        return Optional.of(new LegacyEconomyAdapter(economy, new LegacyResponseMapper(), mock(PlayerResolver.class)));
    }
}
