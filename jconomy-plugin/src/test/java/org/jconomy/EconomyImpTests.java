package org.jconomy;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.ArrayList;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.jconomy.accounts.Account;
import org.jconomy.accounts.AccountBusyException;
import org.jconomy.accounts.AccountDeleter;
import org.jconomy.accounts.AccountLocks;
import org.jconomy.accounts.CachedAccountRepository;
import org.jconomy.accounts.CachedAccountRepositoryFixture;
import org.jconomy.accounts.InMemoryAccountRepository;
import org.jconomy.accounts.LockedAccount;
import org.jconomy.balances.BalanceAccess;
import org.jconomy.config.YamlConfigFixture;
import org.jconomy.presentation.CurrencyFormatter;

import net.milkbowl.vault2.economy.EconomyResponse;
import net.milkbowl.vault2.economy.EconomyResponse.ResponseType;

class EconomyImpTests {

    private PluginContext pluginContext;
    private Logger logger;
    private CapturingLogHandler logHandler;
    private CurrencyFormatter currencyFormatter;
    private InMemoryAccountRepository accounts;
    private CachedAccountRepository accountAccess;
    private BalanceAccess balanceAccess;
    private AccountLocks accountLocks;
    private EconomyImp economy;

    @BeforeEach
    void setUp() {
        pluginContext = mock(PluginContext.class);
        logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logHandler = new CapturingLogHandler();
        logger.addHandler(logHandler);
        currencyFormatter = mock(CurrencyFormatter.class);
        accounts = new InMemoryAccountRepository();
        accountAccess = CachedAccountRepositoryFixture.over(accounts);
        balanceAccess = mock(BalanceAccess.class);
        accountLocks = new AccountLocks(Duration.ofMillis(10));
        economy = economyWithConfig("""
                default-currency: gold
                default-world: default
                currencies:
                  gold:
                    display-name-singular: Gold
                  silver:
                    display-name-singular: Silver
                """);
    }

    private EconomyImp economyWithConfig(String yaml) {
        return new EconomyImp(pluginContext, logger, currencyFormatter, YamlConfigFixture.economyConfig(yaml),
                accountAccess, balanceAccess, new AccountDeleter(accountAccess, balanceAccess, accountLocks), accountLocks);
    }

    // --- default currency names ---

    @Test
    void defaultCurrencyNameSingular_rejects_an_unconfigured_default_currency() {
        var economy = economyWithUnconfiguredDefaultCurrency();

        var thrown = assertThrows(IllegalStateException.class, () -> economy.defaultCurrencyNameSingular("plugin"));

        assertEquals("Default currency is not configured: silver", thrown.getMessage());
    }

    @Test
    void defaultCurrencyNamePlural_rejects_an_unconfigured_default_currency() {
        var economy = economyWithUnconfiguredDefaultCurrency();

        var thrown = assertThrows(IllegalStateException.class, () -> economy.defaultCurrencyNamePlural("plugin"));

        assertEquals("Default currency is not configured: silver", thrown.getMessage());
    }

    private EconomyImp economyWithUnconfiguredDefaultCurrency() {
        return economyWithConfig("""
                default-currency: silver
                currencies:
                  gold:
                    display-name-singular: Gold
                """);
    }

    // --- getBalance ---

    @Test
    void getBalance_returns_balance_amount() {
        var id = UUID.randomUUID();
        when(balanceAccess.get(id, "world", "gold")).thenReturn(Optional.of(BigDecimal.valueOf(100)));

        assertEquals(BigDecimal.valueOf(100), economy.getBalance("plugin", id, "world", "gold"));
    }

    @Test
    void getBalance_returns_zero_when_no_balance_record_exists() {
        when(balanceAccess.get(any(), any(), any())).thenReturn(Optional.empty());

        assertEquals(BigDecimal.ZERO, economy.getBalance("plugin", UUID.randomUUID(), "world", "gold"));
    }

    @Test
    void getBalance_uses_default_world_when_world_is_null() {
        var id = UUID.randomUUID();
        when(balanceAccess.get(id, "default", "gold")).thenReturn(Optional.empty());

        economy.getBalance("plugin", id, null, "gold");

        verify(balanceAccess).get(id, "default", "gold");
    }

    @Test
    void getBalance_uses_default_currency_when_currency_is_null() {
        var id = UUID.randomUUID();
        when(balanceAccess.get(id, "world", "gold")).thenReturn(Optional.empty());

        economy.getBalance("plugin", id, "world", null);

        verify(balanceAccess).get(id, "world", "gold");
    }

    // --- set ---

    @Test
    void set_assigns_balance_and_returns_success() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.set(id, "world", "gold", BigDecimal.valueOf(500))).thenReturn(BigDecimal.valueOf(500));

        var response = economy.set("plugin", id, "world", "gold", BigDecimal.valueOf(500));

        assertEquals(ResponseType.SUCCESS, response.type);
        assertEquals(BigDecimal.valueOf(500), response.amount);
        verify(balanceAccess).set(id, "world", "gold", BigDecimal.valueOf(500));
    }

    @Test
    void set_returns_failure_with_current_balance_when_account_not_found() {
        var id = UUID.randomUUID();
        when(balanceAccess.get(id, "world", "gold")).thenReturn(Optional.empty());

        var response = economy.set("plugin", id, "world", "gold", BigDecimal.valueOf(100));

        assertEquals(ResponseType.FAILURE, response.type);
        assertEquals(BigDecimal.ZERO, response.balance);
        verify(balanceAccess, never()).set(any(), any(), any(), any());
    }

    @Test
    void set_returns_failure_with_current_balance_when_set_throws() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.get(id, "world", "gold")).thenReturn(Optional.of(BigDecimal.valueOf(100)));
        when(balanceAccess.set(any(), any(), any(), any())).thenThrow(new RuntimeException("storage down"));

        var response = economy.set("plugin", id, "world", "gold", BigDecimal.valueOf(500));

        assertEquals(ResponseType.FAILURE, response.type);
        assertEquals(BigDecimal.valueOf(100), response.balance);
        assertEquals("storage down", response.errorMessage);
    }

    @Test
    void set_logs_warning_with_exception_when_set_throws() {
        var id = UUID.randomUUID();
        var failure = new RuntimeException("storage down");
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.set(any(), any(), any(), any())).thenThrow(failure);

        economy.set("plugin", id, "world", "gold", BigDecimal.valueOf(500));

        var warning = logHandler.singleWarning();
        assertEquals("plugin called set but it failed", warning.getMessage());
        assertSame(failure, warning.getThrown());
    }

    @Test
    void set_returns_failure_with_unknown_balance_when_balance_read_throws() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.get(id, "world", "gold")).thenThrow(new RuntimeException("storage down"));

        var response = economy.set("plugin", id, "world", "gold", BigDecimal.valueOf(500));

        assertEquals(ResponseType.FAILURE, response.type);
        assertNull(response.balance);
        verify(balanceAccess, never()).set(any(), any(), any(), any());
    }

    @Test
    void set_response_balance_reflects_new_balance_when_currency_is_null() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.set(id, "world", "gold", BigDecimal.valueOf(250))).thenReturn(BigDecimal.valueOf(250));

        var response = economy.set("plugin", id, "world", null, BigDecimal.valueOf(250));

        assertEquals(ResponseType.SUCCESS, response.type);
        assertEquals(BigDecimal.valueOf(250), response.balance);
    }

    // --- deposit ---

    @Test
    void deposit_adjusts_balance_and_returns_requested_amount_with_new_balance() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.adjust(id, "world", "gold", BigDecimal.valueOf(50))).thenReturn(BigDecimal.valueOf(150));

        var response = economy.deposit("plugin", id, "world", "gold", BigDecimal.valueOf(50));

        assertEquals(ResponseType.SUCCESS, response.type);
        assertEquals(BigDecimal.valueOf(50), response.amount);
        assertEquals(BigDecimal.valueOf(150), response.balance);
    }

    @Test
    void deposit_uses_default_world_and_currency_when_null() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.adjust(id, "default", "gold", BigDecimal.valueOf(50))).thenReturn(BigDecimal.valueOf(50));

        var response = economy.deposit("plugin", id, null, null, BigDecimal.valueOf(50));

        assertEquals(ResponseType.SUCCESS, response.type);
        verify(balanceAccess).adjust(id, "default", "gold", BigDecimal.valueOf(50));
    }

    @Test
    void deposit_returns_failure_without_adjusting_when_account_not_found() {
        var id = UUID.randomUUID();
        when(balanceAccess.get(any(), any(), any())).thenReturn(Optional.empty());

        var response = economy.deposit("plugin", id, "world", "gold", BigDecimal.valueOf(50));

        assertEquals(ResponseType.FAILURE, response.type);
        verify(balanceAccess, never()).adjust(any(), any(), any(), any());
    }

    @Test
    void deposit_returns_failure_with_current_balance_when_adjust_throws() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.get(id, "world", "gold"))
                .thenReturn(Optional.of(BigDecimal.valueOf(100)));
        when(balanceAccess.adjust(any(), any(), any(), any())).thenThrow(new RuntimeException("storage down"));

        var response = economy.deposit("plugin", id, "world", "gold", BigDecimal.valueOf(50));

        assertEquals(ResponseType.FAILURE, response.type);
        assertEquals(BigDecimal.valueOf(100), response.balance);
        assertEquals("storage down", response.errorMessage);
    }

    @Test
    void deposit_logs_warning_with_exception_when_adjust_throws() {
        var id = UUID.randomUUID();
        var failure = new RuntimeException("storage down");
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.adjust(any(), any(), any(), any())).thenThrow(failure);

        economy.deposit("plugin", id, "world", "gold", BigDecimal.valueOf(50));

        var warning = logHandler.singleWarning();
        assertEquals("plugin called deposit but it failed", warning.getMessage());
        assertSame(failure, warning.getThrown());
    }

    @Test
    void withdraw_logs_warning_with_exception_when_adjust_throws() {
        var id = UUID.randomUUID();
        var failure = new RuntimeException("storage down");
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.adjust(any(), any(), any(), any())).thenThrow(failure);

        economy.withdraw("plugin", id, "world", "gold", BigDecimal.valueOf(50));

        var warning = logHandler.singleWarning();
        assertEquals("plugin called withdraw but it failed", warning.getMessage());
        assertSame(failure, warning.getThrown());
    }

    @Test
    void deposit_returns_failure_with_unknown_balance_when_balance_read_throws() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.get(id, "world", "gold")).thenThrow(new RuntimeException("storage down"));

        var response = economy.deposit("plugin", id, "world", "gold", BigDecimal.valueOf(50));

        assertEquals(ResponseType.FAILURE, response.type);
        assertNull(response.balance);
        verify(balanceAccess, never()).adjust(any(), any(), any(), any());
    }

    // --- withdraw ---

    @Test
    void withdraw_adjusts_balance_by_negated_amount_and_returns_requested_amount_with_new_balance() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        when(balanceAccess.adjust(id, "world", "gold", BigDecimal.valueOf(-30))).thenReturn(BigDecimal.valueOf(70));

        var response = economy.withdraw("plugin", id, "world", "gold", BigDecimal.valueOf(30));

        assertEquals(ResponseType.SUCCESS, response.type);
        assertEquals(BigDecimal.valueOf(30), response.amount);
        assertEquals(BigDecimal.valueOf(70), response.balance);
    }

    @Test
    void withdraw_returns_failure_without_adjusting_when_account_not_found() {
        var id = UUID.randomUUID();
        when(balanceAccess.get(any(), any(), any())).thenReturn(Optional.empty());

        var response = economy.withdraw("plugin", id, "world", "gold", BigDecimal.valueOf(30));

        assertEquals(ResponseType.FAILURE, response.type);
        verify(balanceAccess, never()).adjust(any(), any(), any(), any());
    }

    // --- has ---

    @Test
    void has_returns_true_when_balance_exceeds_amount() {
        var id = UUID.randomUUID();
        when(balanceAccess.get(id, "world", "gold"))
                .thenReturn(Optional.of(BigDecimal.valueOf(100)));

        assertTrue(economy.has("plugin", id, "world", "gold", BigDecimal.valueOf(50)));
    }

    @Test
    void has_returns_true_when_balance_equals_amount() {
        var id = UUID.randomUUID();
        when(balanceAccess.get(id, "world", "gold"))
                .thenReturn(Optional.of(BigDecimal.valueOf(100)));

        assertTrue(economy.has("plugin", id, "world", "gold", BigDecimal.valueOf(100)));
    }

    @Test
    void has_returns_false_when_balance_is_less_than_amount() {
        var id = UUID.randomUUID();
        when(balanceAccess.get(id, "world", "gold"))
                .thenReturn(Optional.of(BigDecimal.valueOf(50)));

        assertFalse(economy.has("plugin", id, "world", "gold", BigDecimal.valueOf(100)));
    }

    // --- hasCurrency ---

    @Test
    void hasCurrency_matches_equal_name_from_different_instance() {
        var requested = new String("gold");

        assertTrue(economy.hasCurrency(requested));
    }

    @Test
    void hasCurrency_returns_false_for_unknown_currency() {
        assertFalse(economy.hasCurrency("gems"));
    }

    @Test
    void hasCurrency_is_case_sensitive() {
        assertFalse(economy.hasCurrency("Gold"));
    }

    // --- createAccount ---

    @Test
    void createAccount_returns_true_on_success() {
        var id = UUID.randomUUID();

        assertTrue(economy.createAccount(id, "Alice", "world"));
        assertEquals(Optional.of(new Account(id, "Alice")), accounts.getAccount(id));
    }

    @Test
    void createAccount_returns_false_when_account_already_exists() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));

        assertFalse(economy.createAccount(id, "Alice", "world"));
        assertFalse(accounts.upsertCalled);
    }

    // --- hasAccount ---

    @Test
    void hasAccount_returns_true_when_account_exists() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));

        assertTrue(economy.hasAccount(id));
    }

    @Test
    void hasAccount_returns_false_when_account_does_not_exist() {
        var id = UUID.randomUUID();

        assertFalse(economy.hasAccount(id));
    }

    // --- renameAccount ---

    @Test
    void renameAccount_renames_and_returns_true_when_account_exists() {
        var id = UUID.randomUUID();
        var account = new Account(id, "OldName");
        accounts.store(account);

        assertTrue(economy.renameAccount(id, "NewName"));
        assertEquals("NewName", account.getName());
        assertTrue(accounts.upsertCalled);
    }

    @Test
    void renameAccount_returns_false_when_account_not_found() {
        var id = UUID.randomUUID();

        assertFalse(economy.renameAccount(id, "NewName"));
        assertFalse(accounts.upsertCalled);
    }

    // --- deleteAccount ---

    @Test
    void deleteAccount_removes_account_and_all_balances() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        var durableDeletion = ArgumentCaptor.forClass(Runnable.class);

        assertTrue(economy.deleteAccount("plugin", id));
        verify(balanceAccess).deleteByAccount(eq(id), durableDeletion.capture());
        assertTrue(accounts.getAccount(id).isPresent());
        durableDeletion.getValue().run();
        assertTrue(accounts.getAccount(id).isEmpty());
    }

    @Test
    void deleteAccount_returns_false_and_logs_warning_when_deletion_fails() {
        var id = UUID.randomUUID();
        var failure = new RuntimeException("storage down");
        doThrow(failure).when(balanceAccess).deleteByAccount(eq(id), any());

        assertFalse(economy.deleteAccount("plugin", id));

        var warning = logHandler.singleWarning();
        assertEquals("plugin called deleteAccount but it failed", warning.getMessage());
        assertSame(failure, warning.getThrown());
    }

    // --- getUUIDNameMap ---

    @Test
    void getUUIDNameMap_returns_name_map_of_all_accounts() {
        var id1 = UUID.randomUUID();
        var id2 = UUID.randomUUID();
        accounts.store(new Account(id1, "Alice"));
        accounts.store(new Account(id2, "Bob"));

        var map = economy.getUUIDNameMap();

        assertEquals("Alice", map.get(id1));
        assertEquals("Bob", map.get(id2));
    }

    // --- getAccountName ---

    @Test
    void getAccountName_returns_name_when_account_exists() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));

        assertEquals(Optional.of("Alice"), economy.getAccountName(id));
    }

    @Test
    void getAccountName_returns_empty_when_account_not_found() {
        var id = UUID.randomUUID();

        assertTrue(economy.getAccountName(id).isEmpty());
    }

    // --- config delegation ---

    @Test
    void currencies_delegates_to_config() {

        assertEquals(Set.of("gold", "silver"), economy.currencies());
    }

    @Test
    void getDefaultCurrency_delegates_to_config() {

        assertEquals("gold", economy.getDefaultCurrency("plugin"));
    }

    @Test
    void accountSupportsCurrency_returns_true_for_known_currency() {

        assertTrue(economy.accountSupportsCurrency("plugin", UUID.randomUUID(), "gold", "world"));
    }

    @Test
    void accountSupportsCurrency_returns_false_for_unknown_currency() {

        assertFalse(economy.accountSupportsCurrency("plugin", UUID.randomUUID(), "diamonds", "world"));
    }

    // --- busy accounts ---

    @Test
    void set_returns_failure_with_current_balance_and_logs_when_account_is_busy() {
        var id = storedAccount();
        when(balanceAccess.get(id, "world", "gold")).thenReturn(Optional.of(BigDecimal.valueOf(50)));
        try (var account = LockedAccount.lock(accountLocks, id)) {
            var response = economy.set("plugin", id, "world", "gold", BigDecimal.TEN);

            assertBusy(response, BigDecimal.valueOf(50), "plugin called set but it failed");
        }
        verify(balanceAccess, never()).set(any(), any(), any(), any());
    }

    @Test
    void deposit_returns_failure_with_current_balance_and_logs_when_account_is_busy() {
        var id = storedAccount();
        when(balanceAccess.get(id, "world", "gold")).thenReturn(Optional.of(BigDecimal.valueOf(50)));
        try (var account = LockedAccount.lock(accountLocks, id)) {
            var response = economy.deposit("plugin", id, "world", "gold", BigDecimal.TEN);

            assertBusy(response, BigDecimal.valueOf(50), "plugin called deposit but it failed");
        }
        verify(balanceAccess, never()).adjust(any(), any(), any(), any());
    }

    private void assertBusy(EconomyResponse response, BigDecimal balance, String logged) {
        assertEquals(ResponseType.FAILURE, response.type);
        assertEquals(BigDecimal.ZERO, response.amount);
        assertEquals(balance, response.balance);
        assertTrue(response.errorMessage.contains("is busy"));
        assertLoggedBusy(logged);
    }

    @Test
    void createAccount_returns_false_when_account_is_busy() {
        var id = UUID.randomUUID();
        try (var account = LockedAccount.lock(accountLocks, id)) {
            assertFalse(economy.createAccount(id, "Alice", true));
        }
        assertTrue(accounts.getAccount(id).isEmpty());
    }

    @Test
    void renameAccount_returns_false_and_logs_when_account_is_busy() {
        var id = storedAccount();
        try (var account = LockedAccount.lock(accountLocks, id)) {
            assertFalse(economy.renameAccount("plugin", id, "Bob"));
        }
        assertEquals(Optional.of("Alice"), economy.getAccountName(id));
        assertLoggedBusy("plugin called renameAccount but it failed");
    }

    @Test
    void deleteAccount_returns_false_and_logs_when_account_is_busy() {
        var id = storedAccount();
        try (var account = LockedAccount.lock(accountLocks, id)) {
            assertFalse(economy.deleteAccount("plugin", id));
        }
        verify(balanceAccess, never()).deleteByAccount(any(), any());
        assertLoggedBusy("plugin called deleteAccount but it failed");
    }

    @Test
    void reads_do_not_wait_for_a_busy_account() {
        var id = storedAccount();
        when(balanceAccess.get(id, "default", "gold")).thenReturn(Optional.of(BigDecimal.TEN));
        try (var account = LockedAccount.lock(accountLocks, id)) {
            assertEquals(BigDecimal.TEN, economy.balance("plugin", id));
            assertTrue(economy.has("plugin", id, BigDecimal.ONE));
            assertTrue(economy.hasAccount(id));
        }
        assertTrue(logHandler.warnings.isEmpty());
    }

    private UUID storedAccount() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        return id;
    }

    private void assertLoggedBusy(String message) {
        var warning = logHandler.singleWarning();
        assertEquals(message, warning.getMessage());
        assertInstanceOf(AccountBusyException.class, warning.getThrown());
    }

    private static class CapturingLogHandler extends Handler {
        private final List<LogRecord> warnings = new ArrayList<>();

        @Override
        public void publish(LogRecord record) {
            if (record.getLevel().intValue() >= Level.WARNING.intValue()) warnings.add(record);
        }

        @Override public void flush() {}
        @Override public void close() {}

        LogRecord singleWarning() {
            assertEquals(1, warnings.size());
            return warnings.get(0);
        }
    }
}
