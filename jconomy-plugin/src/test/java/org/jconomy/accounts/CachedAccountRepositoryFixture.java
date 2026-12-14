package org.jconomy.accounts;

import org.jconomy.config.CacheConfig;
import org.jconomy.config.YamlConfigFixture;

public final class CachedAccountRepositoryFixture {

    private CachedAccountRepositoryFixture() {
    }

    public static CachedAccountRepository over(AccountRepository repository) {
        var cacheConfig = new CacheConfig(YamlConfigFixture.jconomyConfig("cache: {lru-limit: 100}"));
        return new CachedAccountRepository(new LruAccountCache(cacheConfig), repository);
    }
}
