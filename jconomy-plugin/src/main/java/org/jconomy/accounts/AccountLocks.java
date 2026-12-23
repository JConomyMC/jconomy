package org.jconomy.accounts;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

public class AccountLocks {

    private final ConcurrentHashMap<UUID, ReentrantLock> locks = new ConcurrentHashMap<>();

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
