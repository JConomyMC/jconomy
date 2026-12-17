package org.jconomy.storage;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;

import org.jconomy.accounts.AccountRepository;
import org.jconomy.balances.BalanceRepository;

class StoragePreparationTests {

    @Test
    void prepare_prepares_repositories_that_need_it() {
        var accounts = mock(AccountRepository.class, withSettings().extraInterfaces(PreparableStorage.class));
        var balances = mock(BalanceRepository.class, withSettings().extraInterfaces(PreparableStorage.class));

        new StoragePreparation(accounts, balances).prepare();

        verify((PreparableStorage) accounts).prepareStorage();
        verify((PreparableStorage) balances).prepareStorage();
    }

    @Test
    void prepare_skips_repositories_that_do_not_need_it() {
        var accounts = mock(AccountRepository.class);
        var balances = mock(BalanceRepository.class, withSettings().extraInterfaces(PreparableStorage.class));

        assertDoesNotThrow(() -> new StoragePreparation(accounts, balances).prepare());

        verify((PreparableStorage) balances).prepareStorage();
    }

    @Test
    void prepare_prepares_one_object_serving_as_both_repositories_once() {
        var both = mock(AccountRepository.class,
                withSettings().extraInterfaces(BalanceRepository.class, PreparableStorage.class));

        new StoragePreparation(both, (BalanceRepository) both).prepare();

        verify((PreparableStorage) both, times(1)).prepareStorage();
    }

    @Test
    void prepare_propagates_a_failure() {
        var accounts = mock(AccountRepository.class, withSettings().extraInterfaces(PreparableStorage.class));
        var failure = new IllegalStateException("database unreachable");
        doThrow(failure).when((PreparableStorage) accounts).prepareStorage();

        var thrown = assertThrows(IllegalStateException.class,
                () -> new StoragePreparation(accounts, mock(BalanceRepository.class)).prepare());

        assertSame(failure, thrown);
    }
}
