package org.jconomy.accounts;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

public class AccountLocks {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);

    private final ConcurrentHashMap<UUID, ReentrantLock> locks = new ConcurrentHashMap<>();
    private final Duration defaultTimeout;

    public AccountLocks() {
        this(DEFAULT_TIMEOUT);
    }

    public AccountLocks(Duration defaultTimeout) {
        this.defaultTimeout = defaultTimeout;
    }

    public <T> T withLock(UUID accountId, Supplier<T> operation) {
        try {
            return withLock(accountId, defaultTimeout, operation);
        } catch (TimeoutException ex) {
            throw new AccountBusyException(accountId, ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AccountBusyException(accountId, ex);
        }
    }

    public <T> T withLock(UUID accountId, Duration timeout, Supplier<T> operation)
            throws TimeoutException, InterruptedException {
        var lock = locks.computeIfAbsent(accountId, id -> new ReentrantLock());
        if (!lock.tryLock() && !lock.tryLock(TimeUnit.NANOSECONDS.convert(timeout), TimeUnit.NANOSECONDS)) {
            throw new TimeoutException(String.format("Account(accountId='%s') is locked", accountId));
        }
        try {
            return operation.get();
        } finally {
            lock.unlock();
        }
    }
}
