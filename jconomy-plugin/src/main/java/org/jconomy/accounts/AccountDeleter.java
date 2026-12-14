package org.jconomy.accounts;

import java.util.UUID;

import org.jconomy.balances.BalanceAccess;

public class AccountDeleter {
    private final CachedAccountRepository accountAccess;
    private final BalanceAccess balanceAccess;

    public AccountDeleter(CachedAccountRepository accountAccess, BalanceAccess balanceAccess) {
        this.accountAccess = accountAccess;
        this.balanceAccess = balanceAccess;
    }

    public void delete(UUID accountId) {
        balanceAccess.deleteByAccount(accountId, () -> accountAccess.deleteAccount(accountId));
    }
}
