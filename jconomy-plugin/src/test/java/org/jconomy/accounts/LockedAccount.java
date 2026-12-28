package org.jconomy.accounts;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;

/** An account whose lock another thread holds until this is closed. */
public final class LockedAccount implements AutoCloseable {

    private final CountDownLatch released = new CountDownLatch(1);
    private final CompletableFuture<Void> holder;

    private LockedAccount(CompletableFuture<Void> holder) {
        this.holder = holder;
    }

    public static LockedAccount lock(AccountLocks locks, UUID accountId) {
        var acquired = new CountDownLatch(1);
        var holder = new CompletableFuture<Void>();
        var account = new LockedAccount(holder);
        var thread = new Thread(() -> {
            try {
                locks.withLock(accountId, Duration.ZERO, () -> {
                    acquired.countDown();
                    await(account.released);
                    return null;
                });
                holder.complete(null);
            } catch (Exception ex) {
                holder.completeExceptionally(ex);
                acquired.countDown();
            }
        }, "locked-account");
        thread.setDaemon(true);
        thread.start();
        await(acquired);
        return account;
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException ex) {
            throw new AssertionError(ex);
        }
    }

    @Override
    public void close() {
        released.countDown();
        holder.join();
    }
}
