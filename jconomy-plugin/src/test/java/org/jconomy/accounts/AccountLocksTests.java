package org.jconomy.accounts;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;

class AccountLocksTests {

    private final AccountLocks locks = new AccountLocks();

    @Test
    void withLock_does_not_wait_for_the_lock_of_another_account() throws Exception {
        var result = locks.withLock(UUID.randomUUID(), Duration.ZERO, () ->
                CompletableFuture.supplyAsync(() -> lockWithoutWaiting(UUID.randomUUID())).join());

        assertEquals("ran", result);
    }

    @Test
    void withLock_acquires_a_free_lock_on_an_interrupted_thread() throws Exception {
        Thread.currentThread().interrupt();
        try {
            assertEquals("ran", locks.withLock(UUID.randomUUID(), Duration.ofSeconds(1), () -> "ran"));
        } finally {
            assertTrue(Thread.interrupted());
        }
    }

    @Test
    void withLock_accepts_a_timeout_too_long_to_count_in_nanoseconds() throws Exception {
        assertEquals("ran", locks.withLock(UUID.randomUUID(), Duration.ofSeconds(Long.MAX_VALUE), () -> "ran"));
    }

    private String lockWithoutWaiting(UUID accountId) {
        try {
            return locks.withLock(accountId, Duration.ZERO, () -> "ran");
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }
}
