package org.jconomy;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import org.jconomy.accounts.Account;
import org.jconomy.balances.BalanceAccess;
import org.jconomy.config.economy.EconomyConfig;
import org.jconomy.config.economy.EconomyConfig.CurrencyOptions;
import org.jconomy.accounts.CachedAccountRepository;
import org.jconomy.accounts.AccountBusyException;
import org.jconomy.accounts.AccountDeleter;
import org.jconomy.accounts.AccountLocks;
import org.jconomy.presentation.CurrencyFormatter;

import net.milkbowl.vault2.economy.EconomyResponse.ResponseType;
import net.milkbowl.vault2.economy.AccountPermission;
import net.milkbowl.vault2.economy.Economy;
import net.milkbowl.vault2.economy.EconomyResponse;

public class EconomyImp implements Economy {
    private final PluginContext plugin;
    private final Logger logger;
    private final CurrencyFormatter currencyFormatter;
    private final EconomyConfig config;
    private final CachedAccountRepository accountAccess;
    private final BalanceAccess balanceAccess;
    private final AccountDeleter accountDeleter;
    private final AccountLocks accountLocks;

    public EconomyImp(PluginContext plugin, Logger logger, CurrencyFormatter currencyFormatter, EconomyConfig config,
            CachedAccountRepository accountAccess, BalanceAccess balanceAccess, AccountDeleter accountDeleter,
            AccountLocks accountLocks) {
        this.plugin = plugin;
        this.logger = logger;
        this.currencyFormatter = currencyFormatter;
        this.config = config;
        this.accountAccess = accountAccess;
        this.balanceAccess = balanceAccess;
        this.accountDeleter = accountDeleter;
        this.accountLocks = accountLocks;
    }

    private String currencyOrDefault(String currency) {
        if (currency == null) {
            return config.getDefaultCurrency();
        }
        return currency;
    }

    private String worldNameOrDefault(String worldName) {
        if (worldName == null) {
            return config.getDefaultWorldName();
        }
        return worldName;
    }

    @Override
    public boolean isEnabled() {
        return plugin.isEnabled();
    }

    @Override
    public String getName() {
        return plugin.getName();
    }

    @Override
    public boolean hasSharedAccountSupport() {
        return false;
    }

    @Override
    public boolean hasMultiCurrencySupport() {
        return true;
    }

    @Override
    public boolean supportsAccountLock() {
        return true;
    }

    @Override
    public <T> T withAccountLock(String pluginName, UUID accountID, Duration timeout, Supplier<T> callback)
            throws TimeoutException, InterruptedException {
        return accountLocks.withLock(accountID, timeout, callback);
    }

    @Override
    public int fractionalDigits(String pluginName) {
        return -1;
    }

    @Override
    public String format(BigDecimal amount) {
        return format(null, amount, getDefaultCurrency(null));
    }

    @Override
    public String format(String pluginName, BigDecimal amount) {
        return format(pluginName, amount, getDefaultCurrency(pluginName));
    }

    @Override
    public String format(BigDecimal amount, String currency) {
        return format(null, amount, currency);
    }

    @Override
    public String format(String pluginName, BigDecimal amount, String currency) {
        return currencyFormatter.format(amount, currency);
    }

    @Override
    public boolean hasCurrency(String currency) {
        return currencies().stream().anyMatch(c -> c.equals(currency));
    }

    @Override
    public String getDefaultCurrency(String pluginName) {
        return config.getDefaultCurrency();
    }

    @Override
    public String defaultCurrencyNamePlural(String pluginName) {
        return defaultCurrencyOptions(pluginName).getDisplayNamePlural();
    }

    @Override
    public String defaultCurrencyNameSingular(String pluginName) {
        return defaultCurrencyOptions(pluginName).getDisplayNameSingular();
    }

    private CurrencyOptions defaultCurrencyOptions(String pluginName) {
        var defaultCurrency = getDefaultCurrency(pluginName);
        return config.getCurrencyOptions(defaultCurrency)
                .orElseThrow(() -> new IllegalStateException("Default currency is not configured: " + defaultCurrency));
    }

    @Override
    public Collection<String> currencies() {
        return config.getAllCurrencyNames();
    }

    @Override
    public boolean createAccount(UUID accountId, String name) {
        return createAccount(accountId, name, false);
    }

    @Override
    public boolean createAccount(UUID accountId, String name, boolean isPlayerAccount) {
        return createAccount(accountId, name, null, false);
    }

    @Override
    public boolean createAccount(UUID accountId, String name, String worldName) {
        return createAccount(accountId, name, worldName, false);
    }

    @Override
    public boolean createAccount(UUID accountId, String name, String worldName, boolean isPlayerAccount) {
        try {
            return accountLocks.withLock(accountId, () -> {
                if (accountAccess.getAccount(accountId).isPresent()) return false;
                accountAccess.save(new Account(accountId, name));
                return true;
            });
        } catch (Exception ex) {
            var message = String.format("Unable to create account(accountId='%s',name='%s'): %s",
                    accountId, name, ex.getMessage());
            logger.warning(message);
            return false;
        }
    }

    @Override
    public Map<UUID, String> getUUIDNameMap() {
        return accountAccess.getAllAccounts().stream()
                .collect(Collectors.toMap(Account::getAccountId, Account::getName));
    }

    @Override
    public Optional<String> getAccountName(UUID accountId) {
        return accountAccess.getAccount(accountId).map(Account::getName);
    }

    @Override
    public boolean accountSupportsCurrency(String plugin, UUID accountId, String currency) {
        return accountSupportsCurrency(plugin, accountId, currency, null);
    }

    @Override
    public boolean accountSupportsCurrency(String plugin, UUID accountId, String currency,
            String worldName) {
        return config.getAllCurrencyNames().contains(currency);
    }

    @Override
    public BigDecimal getBalance(String pluginName, UUID accountId) {
        return getBalance(pluginName, accountId, null);
    }

    @Override
    public BigDecimal getBalance(String pluginName, UUID accountId, String world) {
        return getBalance(pluginName, accountId, world, null);
    }

    @Override
    public BigDecimal getBalance(String pluginName, UUID accountId, String world, String currency) {
        return balanceAccess.get(accountId, worldNameOrDefault(world), currencyOrDefault(currency))
                .orElse(BigDecimal.ZERO);
    }

    @Override
    public boolean has(String pluginName, UUID accountId, BigDecimal amount) {
        return has(pluginName, accountId, null, amount);
    }

    @Override
    public boolean has(String pluginName, UUID accountId, String world, BigDecimal amount) {
        return has(pluginName, accountId, world, config.getDefaultCurrency(), amount);
    }

    @Override
    public boolean has(String pluginName, UUID accountId, String world, String currency,
            BigDecimal amount) {
        return getBalance(pluginName, accountId, world, currency).compareTo(amount) >= 0;
    }

    @Override
    public EconomyResponse set(String pluginName, UUID accountID, BigDecimal amount) {
        return set(pluginName, accountID, null, amount);
    }

    @Override
    public EconomyResponse set(String pluginName, UUID accountID, String worldName, BigDecimal amount) {
        return set(pluginName, accountID, worldName, null, amount);
    }
    
    @Override
    public EconomyResponse set(String pluginName, UUID accountID, String worldName, String currency, BigDecimal amount) {
        return changeBalance(pluginName, "set", accountID, worldName, currency, (world, resolvedCurrency) -> {
            var newBalance = balanceAccess.set(accountID, world, resolvedCurrency, amount);
            return new EconomyResponse(newBalance, newBalance, ResponseType.SUCCESS, "");
        });
    }

    @Override
    public EconomyResponse withdraw(String pluginName, UUID accountId, BigDecimal amount) {
        return withdraw(pluginName, accountId, null, amount);
    }

    @Override
    public EconomyResponse withdraw(String pluginName, UUID accountId, String worldName,
            BigDecimal amount) {
        return withdraw(pluginName, accountId, worldName, null, amount);
    }

    @Override
    public EconomyResponse withdraw(String pluginName, UUID accountId, String worldName,
            String currency, BigDecimal amount) {
        return adjust(pluginName, "withdraw", accountId, worldName, currency, amount, amount.negate());
    }

    @Override
    public EconomyResponse deposit(String pluginName, UUID accountId, BigDecimal amount) {
        return deposit(pluginName, accountId, null, amount);
    }

    @Override
    public EconomyResponse deposit(String pluginName, UUID accountId, String worldName,
            BigDecimal amount) {
        return deposit(pluginName, accountId, worldName, null, amount);
    }

    @Override
    public EconomyResponse deposit(String pluginName, UUID accountId, String worldName,
            String currency, BigDecimal amount) {
        return adjust(pluginName, "deposit", accountId, worldName, currency, amount, amount);
    }

    private EconomyResponse adjust(String pluginName, String calledMethod, UUID accountId, String worldName,
            String currency, BigDecimal requestedAmount, BigDecimal delta) {
        return changeBalance(pluginName, calledMethod, accountId, worldName, currency, (world, resolvedCurrency) -> {
            var newBalance = balanceAccess.adjust(accountId, world, resolvedCurrency, delta);
            return new EconomyResponse(requestedAmount, newBalance, ResponseType.SUCCESS, "");
        });
    }

    private EconomyResponse changeBalance(String pluginName, String calledMethod, UUID accountId, String worldName,
            String currency, BiFunction<String, String, EconomyResponse> change) {
        var resolvedWorld = worldNameOrDefault(worldName);
        var resolvedCurrency = currencyOrDefault(currency);
        try {
            return accountLocks.withLock(accountId, () ->
                    changeLockedBalance(pluginName, calledMethod, accountId, resolvedWorld, resolvedCurrency, change));
        } catch (AccountBusyException ex) {
            var balance = getBalance(pluginName, accountId, resolvedWorld, resolvedCurrency);
            return failedChange(pluginName, calledMethod, balance, ex);
        }
    }

    private EconomyResponse changeLockedBalance(String pluginName, String calledMethod, UUID accountId, String world,
            String currency, BiFunction<String, String, EconomyResponse> change) {
        BigDecimal balance = null;
        try {
            balance = getBalance(pluginName, accountId, world, currency);
            if (accountAccess.getAccount(accountId).isEmpty()) {
                return new EconomyResponse(BigDecimal.ZERO, balance, ResponseType.FAILURE, "Account not found");
            }
            return change.apply(world, currency);
        } catch (Exception ex) {
            return failedChange(pluginName, calledMethod, balance, ex);
        }
    }

    private EconomyResponse failedChange(String pluginName, String calledMethod, BigDecimal balance, Exception ex) {
        logger.log(Level.WARNING, String.format("%s called %s but it failed", pluginName, calledMethod), ex);
        return new EconomyResponse(BigDecimal.ZERO, balance, ResponseType.FAILURE, ex.getMessage());
    }

    private boolean accountsNotSupported(String pluginName, String calledMethod) {
        logger.warning(String.format("%s called %s, but shared accounts are not supported.", pluginName, calledMethod));
        return false;
    }

    @Override
    public boolean createSharedAccount(String arg0, UUID arg1, String arg2,
            UUID arg3) {
        return accountsNotSupported(arg0, "createSharedAccount");
    }

    @Override
    public boolean deleteAccount(String pluginName, UUID accountId) {
        try {
            accountDeleter.delete(accountId);
            return true;
        } catch (Exception ex) {
            logger.log(Level.WARNING, String.format("%s called deleteAccount but it failed", pluginName), ex);
            return false;
        }
    }

    @Override
    public boolean isAccountOwner(String arg0, UUID arg1, UUID arg2) {
        return accountsNotSupported(arg0, "isAccountOwner");
    }

    @Override
    public boolean setOwner(String arg0, UUID arg1, UUID arg2) {
        return accountsNotSupported(arg0, "setOwner");
    }

    @Override
    public boolean isAccountMember(String arg0, UUID arg1, UUID arg2) {
        return accountsNotSupported(arg0, "isAccountMember");
    }

    @Override
    public boolean addAccountMember(String plugin, UUID accountId, UUID arg2) {
        return addAccountMember(plugin, accountId, arg2, new AccountPermission[0]);
    }

    @Override
    public boolean addAccountMember(String arg0, UUID arg1, UUID arg2,
            AccountPermission... arg3) {
        return accountsNotSupported(arg0, "addAccountMember");
    }

    @Override
    public boolean removeAccountMember(String arg0, UUID arg1, UUID arg2) {
        return accountsNotSupported(arg0, "removeAccountMember");
    }

    @Override
    public boolean hasAccountPermission(String arg0, UUID arg1, UUID arg2,
            AccountPermission arg3) {
        return accountsNotSupported(arg0, "hasAccountPermission");
    }

    @Override
    public boolean hasAccount(UUID accountId) {
        return accountAccess.getAccount(accountId).isPresent();
    }

    @Override
    public boolean hasAccount(UUID accountId, String worldName) {
        return accountAccess.getAccount(accountId).isPresent();
    }

    @Override
    public boolean renameAccount(UUID accountId, String name) {
        return renameAccount(null, accountId, name);
    }

    @Override
    public boolean renameAccount(String pluginName, UUID accountId, String name) {
        try {
            return accountLocks.withLock(accountId, () -> {
                var opt = accountAccess.getAccount(accountId);
                if (opt.isEmpty()) {
                    logger.warning(String.format("Account(accountId='%s') does not exist", accountId));
                    return false;
                }
                opt.get().setName(name);
                accountAccess.save(opt.get());
                return true;
            });
        } catch (AccountBusyException ex) {
            logger.log(Level.WARNING, String.format("%s called renameAccount but it failed", pluginName), ex);
            return false;
        }
    }

    @Override
    public boolean updateAccountPermission(String pluginName, UUID accountId, UUID name,
            AccountPermission arg3, boolean arg4) {
        return accountsNotSupported(pluginName, "updateAccountPermission");
    }
    
}
