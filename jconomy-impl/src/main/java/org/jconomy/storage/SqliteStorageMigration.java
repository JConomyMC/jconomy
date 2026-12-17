package org.jconomy.storage;

import org.jconomy.accounts.AccountRepository;
import org.jconomy.accounts.SqliteAccountRepository;
import org.jconomy.balances.BalanceRepository;
import org.jconomy.balances.SqliteBalanceRepository;

public class SqliteStorageMigration {
    private final AccountRepository accounts;
    private final BalanceRepository balances;
    private final SqliteMigrator migrator;

    public SqliteStorageMigration(AccountRepository accounts, BalanceRepository balances, SqliteMigrator migrator) {
        this.accounts = accounts;
        this.balances = balances;
        this.migrator = migrator;
    }

    public void migrateIfUsed() {
        if (accounts instanceof SqliteAccountRepository || balances instanceof SqliteBalanceRepository) {
            migrator.migrate();
        }
    }
}
