package org.jconomy.accounts;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.jconomy.balances.BalanceAccess;

class AccountDeleterTests {

    private InMemoryAccountRepository accounts;
    private BalanceAccess balanceAccess;
    private AccountLocks accountLocks;
    private AccountDeleter deleter;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryAccountRepository();
        balanceAccess = mock(BalanceAccess.class);
        accountLocks = new AccountLocks(Duration.ofMillis(10));
        deleter = new AccountDeleter(CachedAccountRepositoryFixture.over(accounts), balanceAccess, accountLocks);
    }

    @Test
    void delete_deletes_account_as_durable_deletion_of_its_balances() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        var durableDeletion = ArgumentCaptor.forClass(Runnable.class);

        deleter.delete(id);

        verify(balanceAccess).deleteByAccount(eq(id), durableDeletion.capture());
        assertTrue(accounts.getAccount(id).isPresent());
        durableDeletion.getValue().run();
        assertTrue(accounts.getAccount(id).isEmpty());
    }

    @Test
    void delete_propagates_failure() {
        var id = UUID.randomUUID();
        doThrow(new RuntimeException("boom")).when(balanceAccess).deleteByAccount(eq(id), any());

        assertThrows(RuntimeException.class, () -> deleter.delete(id));
    }

    @Test
    void delete_waits_for_the_account_and_fails_when_it_stays_busy() {
        var id = UUID.randomUUID();
        accounts.store(new Account(id, "Alice"));
        try (var account = LockedAccount.lock(accountLocks, id)) {
            assertThrows(AccountBusyException.class, () -> deleter.delete(id));
        }
        verify(balanceAccess, never()).deleteByAccount(any(), any());

        deleter.delete(id);

        verify(balanceAccess).deleteByAccount(eq(id), any());
    }
}
