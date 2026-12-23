package org.jconomy.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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
    private static final Duration SHORT_TIMEOUT = Duration.ofMillis(200);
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

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void a_free_lock_is_acquired_without_a_timeout(long timeoutMillis) throws Exception {
        var result = economy().withAccountLock(PLUGIN, createAccount(), Duration.ofMillis(timeoutMillis), () -> "ran");

        assertEquals("ran", result);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void a_held_lock_fails_immediately_without_a_timeout(long timeoutMillis) throws Exception {
        var account = createAccount();
        try (var held = holdLock(account)) {
            assertTimeout(Duration.ofSeconds(1), () -> assertTimesOut(account, Duration.ofMillis(timeoutMillis)));
        }
    }

    @Test
    void the_callback_does_not_run_when_the_timeout_expires() throws Exception {
        var account = createAccount();
        try (var held = holdLock(account)) {
            assertTimesOut(account, SHORT_TIMEOUT);
        }
    }

    private void assertTimesOut(UUID account, Duration timeout) {
        var ran = new AtomicBoolean();

        assertThrows(TimeoutException.class,
                () -> economy().withAccountLock(PLUGIN, account, timeout, () -> {
                    ran.set(true);
                    return null;
                }));

        assertFalse(ran.get(), "The callback ran without the lock");
    }

    @Test
    void the_callback_does_not_run_when_the_thread_is_interrupted_while_waiting() throws Exception {
        var account = createAccount();
        var ran = new AtomicBoolean();
        try (var held = holdLock(account)) {
            var waiting = lockInBackground(account, () -> {
                ran.set(true);
                return null;
            });
            waiting.assertWaits("a callback");

            waiting.interrupt();

            assertThrows(InterruptedException.class, waiting::result);
        }
        assertFalse(ran.get(), "The callback ran without the lock");
    }

    @Test
    void a_callback_waits_for_the_callback_that_holds_the_lock() throws Exception {
        var account = createAccount();
        BackgroundCall<String> waiting;
        try (var held = holdLock(account)) {
            waiting = lockInBackground(account, () -> "ran");
            waiting.assertWaits("a callback");
        }
        assertEquals("ran", waiting.result());
    }

    @Test
    void an_exception_propagates_unchanged_and_releases_the_lock() throws Exception {
        assertPropagatesAndReleases(new IllegalStateException("thrown by the callback"));
    }

    @Test
    void an_error_propagates_unchanged_and_releases_the_lock() throws Exception {
        assertPropagatesAndReleases(new AssertionError("thrown by the callback"));
    }

    private void assertPropagatesAndReleases(Throwable expected) throws Exception {
        var account = createAccount();

        var thrown = assertThrows(Throwable.class,
                () -> economy().withAccountLock(PLUGIN, account, LONG_TIMEOUT, () -> {
                    throw AccountLockTests.<RuntimeException>unchecked(expected);
                }));

        assertSame(expected, thrown);
        assertLockIsFree(account);
    }

    @SuppressWarnings("unchecked")
    private static <E extends Throwable> E unchecked(Throwable throwable) throws E {
        throw (E) throwable;
    }

    private void assertLockIsFree(UUID account) throws Exception {
        var acquired = BackgroundCall.start(
                () -> economy().withAccountLock(PLUGIN, account, Duration.ZERO, () -> true));

        assertTrue(acquired.result());
    }

    @Test
    void a_callback_locks_the_same_account_again_without_waiting() throws Exception {
        var account = createAccount();

        var waiting = economy().withAccountLock(PLUGIN, account, LONG_TIMEOUT, () -> {
            assertEquals("nested", lock(account, Duration.ZERO, () -> "nested"));
            var other = lockInBackground(account, () -> "ran");
            other.assertWaits("a callback, after a nested lock was released,");
            return other;
        });

        assertEquals("ran", waiting.result());
    }

    @Test
    void a_callback_locks_another_account() throws Exception {
        var account = createAccount();
        var other = createAccount();

        var waiting = economy().withAccountLock(PLUGIN, account, LONG_TIMEOUT,
                () -> lock(other, LONG_TIMEOUT, () -> {
                    var blocked = lockInBackground(other, () -> "ran");
                    blocked.assertWaits("a callback on the nested account");
                    return blocked;
                }));

        assertEquals("ran", waiting.result());
        assertLockIsFree(account);
        assertLockIsFree(other);
    }

    @Test
    void callbacks_that_lock_each_others_accounts_end_by_timeout() throws Exception {
        var account = createAccount();
        var other = createAccount();
        var bothRunning = new CountDownLatch(2);

        var first = lockThenLock(account, other, bothRunning);
        var second = lockThenLock(other, account, bothRunning);

        var outcomes = List.of(first.result(), second.result());
        assertNotEquals(List.of(NestedLock.ACQUIRED, NestedLock.ACQUIRED), outcomes);
        assertLockIsFree(account);
        assertLockIsFree(other);
    }

    private enum NestedLock { NOT_ATTEMPTED, ACQUIRED, TIMED_OUT }

    private BackgroundCall<NestedLock> lockThenLock(UUID account, UUID other, CountDownLatch bothRunning) {
        return lockInBackground(account, () -> {
            if (!meet(bothRunning)) return NestedLock.NOT_ATTEMPTED;
            try {
                return economy().withAccountLock(PLUGIN, other, SHORT_TIMEOUT, () -> NestedLock.ACQUIRED);
            } catch (TimeoutException ex) {
                return NestedLock.TIMED_OUT;
            } catch (InterruptedException ex) {
                throw new AssertionError(ex);
            }
        });
    }

    private HeldLock holdLock(UUID account) throws Exception {
        return HeldLock.acquire(economy(), PLUGIN, account, LONG_TIMEOUT);
    }

    private <T> BackgroundCall<T> lockInBackground(UUID account, Supplier<T> callback) {
        return BackgroundCall.start(() -> economy().withAccountLock(PLUGIN, account, LONG_TIMEOUT, callback));
    }

    /** Locks an account from inside a callback, which can't throw the lock's checked exceptions. */
    private <T> T lock(UUID account, Duration timeout, Supplier<T> callback) {
        try {
            return economy().withAccountLock(PLUGIN, account, timeout, callback);
        } catch (TimeoutException | InterruptedException ex) {
            throw new AssertionError("The nested lock wasn't acquired", ex);
        }
    }

    /**
     * Holds two callbacks until both are running. A provider may lock more than the account it's asked
     * to, so that they run one after the other; then the first gives up here and returns false.
     */
    private static boolean meet(CountDownLatch bothRunning) {
        bothRunning.countDown();
        try {
            return bothRunning.await(1, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            throw new AssertionError(ex);
        }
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
