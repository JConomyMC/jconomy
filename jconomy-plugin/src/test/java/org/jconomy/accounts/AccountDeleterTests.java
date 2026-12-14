package org.jconomy.accounts;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.jconomy.balances.BalanceAccess;

class AccountDeleterTests {

    private InMemoryAccountRepository accounts;
    private BalanceAccess balanceAccess;
    private AccountDeleter deleter;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryAccountRepository();
        balanceAccess = mock(BalanceAccess.class);
        deleter = new AccountDeleter(CachedAccountRepositoryFixture.over(accounts), balanceAccess);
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
}
