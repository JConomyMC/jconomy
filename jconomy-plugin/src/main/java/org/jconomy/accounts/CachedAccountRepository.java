package org.jconomy.accounts;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class CachedAccountRepository {

    private final LruAccountCache cache;
    private final AccountRepository repository;

    public CachedAccountRepository(LruAccountCache cache, AccountRepository repository) {
        this.cache = cache;
        this.repository = repository;
    }

    public Optional<Account> getAccount(UUID accountId) {
        return cache.get(accountId).or(() -> {
            var account = repository.getAccount(accountId);
            account.ifPresent(cache::put);
            return account;
        });
    }

    public List<Account> getAllAccounts() {
        return repository.getAllAccounts();
    }

    public void save(Account account) {
        repository.upsert(account);
        cache.put(account);
    }

    public void deleteAccount(UUID accountId) {
        repository.deleteAccount(accountId);
        cache.remove(accountId);
    }
}
