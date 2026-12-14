package org.jconomy.accounts;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jconomy.config.CacheConfig;

public class LruAccountCache {

    private final Map<UUID, Account> accounts;

    public LruAccountCache(CacheConfig config) {
        accounts = Collections.synchronizedMap(
            new LinkedHashMap<UUID, Account>(config.getLruLimit(), 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<UUID, Account> eldest) {
                    return size() > config.getLruLimit();
                }
            }
        );
    }

    public Optional<Account> get(UUID accountId) {
        return Optional.ofNullable(accounts.get(accountId));
    }

    public void put(Account account) {
        accounts.put(account.getAccountId(), account);
    }

    public void remove(UUID accountId) {
        accounts.remove(accountId);
    }
}
