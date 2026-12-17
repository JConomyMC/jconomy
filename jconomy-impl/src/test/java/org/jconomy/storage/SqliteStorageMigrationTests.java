package org.jconomy.storage;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;

import org.jconomy.accounts.AccountRepository;
import org.jconomy.accounts.SqliteAccountRepository;
import org.jconomy.balances.BalanceRepository;
import org.jconomy.balances.SqliteBalanceRepository;

class SqliteStorageMigrationTests {

    private final SqlConnectionFactory connectionFactory = mock(SqlConnectionFactory.class);
    private final SqliteMigrator migrator = mock(SqliteMigrator.class);

    @Test
    void migrateIfUsed_migrates_when_both_repositories_use_sqlite() {
        new SqliteStorageMigration(sqliteAccounts(), sqliteBalances(), migrator).migrateIfUsed();

        verify(migrator).migrate();
    }

    @Test
    void migrateIfUsed_does_not_migrate_when_both_repositories_are_replaced() {
        new SqliteStorageMigration(mock(AccountRepository.class), mock(BalanceRepository.class), migrator)
                .migrateIfUsed();

        verify(migrator, never()).migrate();
    }

    @Test
    void migrateIfUsed_migrates_when_only_the_account_repository_is_replaced() {
        new SqliteStorageMigration(mock(AccountRepository.class), sqliteBalances(), migrator).migrateIfUsed();

        verify(migrator).migrate();
    }

    @Test
    void migrateIfUsed_migrates_when_only_the_balance_repository_is_replaced() {
        new SqliteStorageMigration(sqliteAccounts(), mock(BalanceRepository.class), migrator).migrateIfUsed();

        verify(migrator).migrate();
    }

    private SqliteAccountRepository sqliteAccounts() {
        return new SqliteAccountRepository(connectionFactory);
    }

    private SqliteBalanceRepository sqliteBalances() {
        return new SqliteBalanceRepository(connectionFactory);
    }
}
