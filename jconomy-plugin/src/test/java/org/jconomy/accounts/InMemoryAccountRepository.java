package org.jconomy.accounts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class InMemoryAccountRepository implements AccountRepository {
    private final Map<UUID, Account> store = new HashMap<>();
    public boolean getAccountCalled = false;
    public boolean upsertCalled = false;
    public boolean deleteAccountCalled = false;

    public void store(Account account) {
        store.put(account.getAccountId(), account);
    }

    @Override
    public Optional<Account> getAccount(UUID accountId) {
        getAccountCalled = true;
        return Optional.ofNullable(store.get(accountId));
    }

    @Override
    public List<Account> getAllAccounts() {
        return new ArrayList<>(store.values());
    }

    @Override
    public void upsert(Account account) {
        upsertCalled = true;
        store.put(account.getAccountId(), account);
    }

    @Override
    public void deleteAccount(UUID accountId) {
        deleteAccountCalled = true;
        store.remove(accountId);
    }
}
