package org.jconomy.accounts;

import java.util.UUID;

import org.jconomy.balances.BalanceAccess;

public class AccountDeleter {
    private final CachedAccountRepository accountAccess;
    private final BalanceAccess balanceAccess;
    private final AccountLocks accountLocks;

    public AccountDeleter(CachedAccountRepository accountAccess, BalanceAccess balanceAccess, AccountLocks accountLocks) {
        this.accountAccess = accountAccess;
        this.balanceAccess = balanceAccess;
        this.accountLocks = accountLocks;
    }

    public void delete(UUID accountId) {
        accountLocks.withLock(accountId, () -> {
            balanceAccess.deleteByAccount(accountId, () -> accountAccess.deleteAccount(accountId));
            return null;
        });
    }
}
