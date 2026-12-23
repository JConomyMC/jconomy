package org.jconomy.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import net.milkbowl.vault2.economy.Economy;

/**
 * Checks an economy provider against the rules for {@link Economy#withAccountLock}. A provider runs
 * them by extending this class in its own tests and supplying the economy to test.
 *
 * <p>The provider's own changes to an account, such as those its commands make, can't be reached
 * through the API, so these tests don't cover them. The provider tests them itself.</p>
 */
@Timeout(60)
public abstract class AccountLockTests {

    private static final String PLUGIN = "account-lock-tests";
    private static final Duration LONG_TIMEOUT = Duration.ofSeconds(30);

    /**
     * Returns the economy to test. It must be the same instance for the whole of a test.
     *
     * @return the economy to test
     */
    protected abstract Economy economy();

    @Test
    void supportsAccountLock_returns_true() {
        assertTrue(economy().supportsAccountLock());
    }

    @Test
    void callback_runs_once_on_the_calling_thread_and_its_result_is_returned() throws Exception {
        assertCallbackRunsOnceOnTheCallingThread(createAccount());
    }

    @Test
    void callback_runs_when_the_account_does_not_exist() throws Exception {
        var account = UUID.randomUUID();
        assertFalse(economy().hasAccount(account));

        assertCallbackRunsOnceOnTheCallingThread(account);
    }

    private void assertCallbackRunsOnceOnTheCallingThread(UUID account)
            throws TimeoutException, InterruptedException {
        var runs = new AtomicInteger();
        var thread = new AtomicReference<Thread>();
        var expected = new Object();

        var result = economy().withAccountLock(PLUGIN, account, LONG_TIMEOUT, () -> {
            runs.incrementAndGet();
            thread.set(Thread.currentThread());
            return expected;
        });

        assertSame(expected, result);
        assertEquals(1, runs.get());
        assertSame(Thread.currentThread(), thread.get());
    }

    private UUID createAccount() {
        var account = UUID.randomUUID();
        assertTrue(economy().createAccount(account, nameFor(account), true), "The test's account wasn't created");
        return account;
    }

    private static String nameFor(UUID account) {
        return "p" + account.toString().substring(0, 8);
    }
}
