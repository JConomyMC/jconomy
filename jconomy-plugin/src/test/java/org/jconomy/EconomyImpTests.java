package org.jconomy;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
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
import org.jconomy.accounts.AccountAccess;
import org.jconomy.accounts.AccountDeleter;
import org.jconomy.balances.BalanceAccess;
import org.jconomy.config.economy.EconomyConfig;
import org.jconomy.presentation.CurrencyFormatter;

import net.milkbowl.vault2.economy.EconomyResponse.ResponseType;

class EconomyImpTests {

    private PluginContext pluginContext;
    private Logger logger;
    private CapturingLogHandler logHandler;
    private CurrencyFormatter currencyFormatter;
    private EconomyConfig config;
    private AccountAccess accountAccess;
    private BalanceAccess balanceAccess;
    private EconomyImp economy;

    @BeforeEach
    void setUp() {
        pluginContext = mock(PluginContext.class);
        logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logHandler = new CapturingLogHandler();
        logger.addHandler(logHandler);
        currencyFormatter = mock(CurrencyFormatter.class);
        config = mock(EconomyConfig.class);
        accountAccess = mock(AccountAccess.class);
        balanceAccess = mock(BalanceAccess.class);
        economy = new EconomyImp(pluginContext, logger, currencyFormatter, config, accountAccess, balanceAccess,
                new AccountDeleter(accountAccess, balanceAccess));
    }

    // --- default currency names ---

    @Test
    void defaultCurrencyNameSingular_rejects_an_unconfigured_default_currency() {
        when(config.getDefaultCurrency()).thenReturn("silver");

        var thrown = assertThrows(IllegalStateException.class, () -> economy.defaultCurrencyNameSingular("plugin"));

        assertEquals("Default currency is not configured: silver", thrown.getMessage());
    }

    @Test
    void defaultCurrencyNamePlural_rejects_an_unconfigured_default_currency() {
        when(config.getDefaultCurrency()).thenReturn("silver");

        var thrown = assertThrows(IllegalStateException.class, () -> economy.defaultCurrencyNamePlural("plugin"));

        assertEquals("Default currency is not configured: silver", thrown.getMessage());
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
        when(config.getDefaultWorldName()).thenReturn("default");
        when(balanceAccess.get(id, "default", "gold")).thenReturn(Optional.empty());

        economy.getBalance("plugin", id, null, "gold");

        verify(balanceAccess).get(id, "default", "gold");
    }

    @Test
    void getBalance_uses_default_currency_when_currency_is_null() {
        var id = UUID.randomUUID();
        when(config.getDefaultCurrency()).thenReturn("gold");
        when(balanceAccess.get(id, "world", "gold")).thenReturn(Optional.empty());

        economy.getBalance("plugin", id, "world", null);

        verify(balanceAccess).get(id, "world", "gold");
    }

    // --- set ---

    @Test
    void set_assigns_balance_and_returns_success() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
        when(balanceAccess.set(id, "world", "gold", BigDecimal.valueOf(500))).thenReturn(BigDecimal.valueOf(500));

        var response = economy.set("plugin", id, "world", "gold", BigDecimal.valueOf(500));

        assertEquals(ResponseType.SUCCESS, response.type);
        assertEquals(BigDecimal.valueOf(500), response.amount);
        verify(balanceAccess).set(id, "world", "gold", BigDecimal.valueOf(500));
    }

    @Test
    void set_returns_failure_with_current_balance_when_account_not_found() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.empty());
        when(balanceAccess.get(id, "world", "gold")).thenReturn(Optional.empty());

        var response = economy.set("plugin", id, "world", "gold", BigDecimal.valueOf(100));

        assertEquals(ResponseType.FAILURE, response.type);
        assertEquals(BigDecimal.ZERO, response.balance);
        verify(balanceAccess, never()).set(any(), any(), any(), any());
    }

    @Test
    void set_returns_failure_with_current_balance_when_set_throws() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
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
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
        when(balanceAccess.set(any(), any(), any(), any())).thenThrow(failure);

        economy.set("plugin", id, "world", "gold", BigDecimal.valueOf(500));

        var warning = logHandler.singleWarning();
        assertEquals("plugin called set but it failed", warning.getMessage());
        assertSame(failure, warning.getThrown());
    }

    @Test
    void set_returns_failure_with_unknown_balance_when_balance_read_throws() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
        when(balanceAccess.get(id, "world", "gold")).thenThrow(new RuntimeException("storage down"));

        var response = economy.set("plugin", id, "world", "gold", BigDecimal.valueOf(500));

        assertEquals(ResponseType.FAILURE, response.type);
        assertNull(response.balance);
        verify(balanceAccess, never()).set(any(), any(), any(), any());
    }

    @Test
    void set_response_balance_reflects_new_balance_when_currency_is_null() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
        when(config.getDefaultCurrency()).thenReturn("gold");
        when(balanceAccess.set(id, "world", "gold", BigDecimal.valueOf(250))).thenReturn(BigDecimal.valueOf(250));

        var response = economy.set("plugin", id, "world", null, BigDecimal.valueOf(250));

        assertEquals(ResponseType.SUCCESS, response.type);
        assertEquals(BigDecimal.valueOf(250), response.balance);
    }

    // --- deposit ---

    @Test
    void deposit_adjusts_balance_and_returns_requested_amount_with_new_balance() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
        when(balanceAccess.adjust(id, "world", "gold", BigDecimal.valueOf(50))).thenReturn(BigDecimal.valueOf(150));

        var response = economy.deposit("plugin", id, "world", "gold", BigDecimal.valueOf(50));

        assertEquals(ResponseType.SUCCESS, response.type);
        assertEquals(BigDecimal.valueOf(50), response.amount);
        assertEquals(BigDecimal.valueOf(150), response.balance);
    }

    @Test
    void deposit_uses_default_world_and_currency_when_null() {
        var id = UUID.randomUUID();
        when(config.getDefaultWorldName()).thenReturn("default");
        when(config.getDefaultCurrency()).thenReturn("gold");
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
        when(balanceAccess.adjust(id, "default", "gold", BigDecimal.valueOf(50))).thenReturn(BigDecimal.valueOf(50));

        var response = economy.deposit("plugin", id, null, null, BigDecimal.valueOf(50));

        assertEquals(ResponseType.SUCCESS, response.type);
        verify(balanceAccess).adjust(id, "default", "gold", BigDecimal.valueOf(50));
    }

    @Test
    void deposit_returns_failure_without_adjusting_when_account_not_found() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.empty());
        when(balanceAccess.get(any(), any(), any())).thenReturn(Optional.empty());

        var response = economy.deposit("plugin", id, "world", "gold", BigDecimal.valueOf(50));

        assertEquals(ResponseType.FAILURE, response.type);
        verify(balanceAccess, never()).adjust(any(), any(), any(), any());
    }

    @Test
    void deposit_returns_failure_with_current_balance_when_adjust_throws() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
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
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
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
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
        when(balanceAccess.adjust(any(), any(), any(), any())).thenThrow(failure);

        economy.withdraw("plugin", id, "world", "gold", BigDecimal.valueOf(50));

        var warning = logHandler.singleWarning();
        assertEquals("plugin called withdraw but it failed", warning.getMessage());
        assertSame(failure, warning.getThrown());
    }

    @Test
    void deposit_returns_failure_with_unknown_balance_when_balance_read_throws() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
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
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));
        when(balanceAccess.adjust(id, "world", "gold", BigDecimal.valueOf(-30))).thenReturn(BigDecimal.valueOf(70));

        var response = economy.withdraw("plugin", id, "world", "gold", BigDecimal.valueOf(30));

        assertEquals(ResponseType.SUCCESS, response.type);
        assertEquals(BigDecimal.valueOf(30), response.amount);
        assertEquals(BigDecimal.valueOf(70), response.balance);
    }

    @Test
    void withdraw_returns_failure_without_adjusting_when_account_not_found() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.empty());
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
        var configured = "coins";
        var requested = new String("coins");
        assertNotSame(configured, requested);
        when(config.getAllCurrencyNames()).thenReturn(Set.of(configured));

        assertTrue(economy.hasCurrency(requested));
    }

    @Test
    void hasCurrency_returns_false_for_unknown_currency() {
        when(config.getAllCurrencyNames()).thenReturn(Set.of("coins"));

        assertFalse(economy.hasCurrency("gems"));
    }

    @Test
    void hasCurrency_is_case_sensitive() {
        when(config.getAllCurrencyNames()).thenReturn(Set.of("coins"));

        assertFalse(economy.hasCurrency("Coins"));
    }

    // --- createAccount ---

    @Test
    void createAccount_returns_true_on_success() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.empty());

        assertTrue(economy.createAccount(id, "Alice", "world"));
        verify(accountAccess).save(new Account(id, "Alice"));
    }

    @Test
    void createAccount_returns_false_when_account_already_exists() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));

        assertFalse(economy.createAccount(id, "Alice", "world"));
        verify(accountAccess, never()).save(any());
    }

    // --- hasAccount ---

    @Test
    void hasAccount_returns_true_when_account_exists() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));

        assertTrue(economy.hasAccount(id));
    }

    @Test
    void hasAccount_returns_false_when_account_does_not_exist() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.empty());

        assertFalse(economy.hasAccount(id));
    }

    // --- renameAccount ---

    @Test
    void renameAccount_renames_and_returns_true_when_account_exists() {
        var id = UUID.randomUUID();
        var account = new Account(id, "OldName");
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(account));

        assertTrue(economy.renameAccount(id, "NewName"));
        assertEquals("NewName", account.getName());
        verify(accountAccess).save(account);
    }

    @Test
    void renameAccount_returns_false_when_account_not_found() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.empty());

        assertFalse(economy.renameAccount(id, "NewName"));
        verify(accountAccess, never()).save(any());
    }

    // --- deleteAccount ---

    @Test
    void deleteAccount_removes_account_and_all_balances() {
        var id = UUID.randomUUID();
        var durableDeletion = ArgumentCaptor.forClass(Runnable.class);

        assertTrue(economy.deleteAccount("plugin", id));
        verify(balanceAccess).deleteByAccount(eq(id), durableDeletion.capture());
        durableDeletion.getValue().run();
        verify(accountAccess).deleteAccount(id);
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
        when(accountAccess.getAllAccounts()).thenReturn(List.of(
                new Account(id1, "Alice"),
                new Account(id2, "Bob")));

        var map = economy.getUUIDNameMap();

        assertEquals("Alice", map.get(id1));
        assertEquals("Bob", map.get(id2));
    }

    // --- getAccountName ---

    @Test
    void getAccountName_returns_name_when_account_exists() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.of(new Account(id, "Alice")));

        assertEquals(Optional.of("Alice"), economy.getAccountName(id));
    }

    @Test
    void getAccountName_returns_empty_when_account_not_found() {
        var id = UUID.randomUUID();
        when(accountAccess.getAccount(id)).thenReturn(Optional.empty());

        assertTrue(economy.getAccountName(id).isEmpty());
    }

    // --- config delegation ---

    @Test
    void currencies_delegates_to_config() {
        when(config.getAllCurrencyNames()).thenReturn(Set.of("gold", "silver"));

        assertEquals(Set.of("gold", "silver"), economy.currencies());
    }

    @Test
    void getDefaultCurrency_delegates_to_config() {
        when(config.getDefaultCurrency()).thenReturn("gold");

        assertEquals("gold", economy.getDefaultCurrency("plugin"));
    }

    @Test
    void accountSupportsCurrency_returns_true_for_known_currency() {
        when(config.getAllCurrencyNames()).thenReturn(Set.of("gold", "silver"));

        assertTrue(economy.accountSupportsCurrency("plugin", UUID.randomUUID(), "gold", "world"));
    }

    @Test
    void accountSupportsCurrency_returns_false_for_unknown_currency() {
        when(config.getAllCurrencyNames()).thenReturn(Set.of("gold", "silver"));

        assertFalse(economy.accountSupportsCurrency("plugin", UUID.randomUUID(), "diamonds", "world"));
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
