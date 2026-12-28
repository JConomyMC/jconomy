package org.jconomy.vault;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import net.milkbowl.vault2.economy.Economy;

/** An account's lock, held by a callback on another thread until this is closed. */
final class HeldLock implements AutoCloseable {

    private final CountDownLatch acquired = new CountDownLatch(1);
    private final CountDownLatch released = new CountDownLatch(1);
    private final BackgroundCall<Void> holder;

    private HeldLock(Economy economy, String pluginName, UUID account, Duration timeout) {
        holder = BackgroundCall.start(() -> economy.withAccountLock(pluginName, account, timeout, () -> {
            acquired.countDown();
            awaitRelease();
            return null;
        }));
    }

    static HeldLock acquire(Economy economy, String pluginName, UUID account, Duration timeout) throws Exception {
        var lock = new HeldLock(economy, pluginName, account, timeout);
        while (!lock.acquired.await(10, TimeUnit.MILLISECONDS)) {
            if (lock.holder.isDone()) lock.holder.result();
        }
        return lock;
    }

    private void awaitRelease() {
        try {
            released.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() throws Exception {
        released.countDown();
        holder.result();
    }
}
