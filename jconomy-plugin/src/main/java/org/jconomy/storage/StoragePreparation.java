package org.jconomy.storage;

import java.util.stream.Stream;

import org.jconomy.accounts.AccountRepository;
import org.jconomy.balances.BalanceRepository;

public class StoragePreparation {
    private final AccountRepository accounts;
    private final BalanceRepository balances;

    public StoragePreparation(AccountRepository accounts, BalanceRepository balances) {
        this.accounts = accounts;
        this.balances = balances;
    }

    public void prepare() {
        Stream.of(accounts, balances)
                .distinct()
                .filter(PreparableStorage.class::isInstance)
                .map(PreparableStorage.class::cast)
                .forEach(PreparableStorage::prepareStorage);
    }
}
