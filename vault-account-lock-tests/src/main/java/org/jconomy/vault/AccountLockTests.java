package org.jconomy.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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

    /**
     * Returns the provider's economy for the legacy Vault API, backed by the same accounts as
     * {@link #economy()}. The tests that need it are skipped if it's empty.
     *
     * @return the legacy economy, or empty if the provider has none
     */
    protected Optional<net.milkbowl.vault.economy.Economy> legacyEconomy() {
        return Optional.empty();
    }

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

    @ParameterizedTest
    @EnumSource
    void a_change_from_another_thread_waits_until_the_callback_completes(AccountChange change) throws Exception {
        var account = accountFor(change);
        var before = stateOf(account);

        var waiting = economy().withAccountLock(PLUGIN, account, LONG_TIMEOUT, () -> {
            var changing = BackgroundCall.start(() -> change.apply(economy(), PLUGIN, account));
            changing.assertWaits(change.name());
            assertEquals(before, stateOf(account));
            return changing;
        });

        assertTrue(waiting.result(), change + " failed after the callback completed");
        assertNotEquals(before, stateOf(account));
    }

    @Test
    void a_change_in_any_world_and_currency_waits_until_the_callback_completes() throws Exception {
        var account = createFundedAccount();

        var waiting = economy().withAccountLock(PLUGIN, account, LONG_TIMEOUT, () ->
                economy().currencies().stream().map(currency -> {
                    var changing = BackgroundCall.start(
                            () -> economy().deposit(PLUGIN, account, "another_world", currency, BigDecimal.TEN));
                    changing.assertWaits("A deposit of " + currency + " in another world");
                    return changing;
                }).toList());

        for (var changing : waiting) {
            changing.result();
        }
    }

    @ParameterizedTest
    @EnumSource
    void a_callback_changes_the_account_it_locks(AccountChange change) throws Exception {
        var account = accountFor(change);
        var before = stateOf(account);

        var changed = economy().withAccountLock(PLUGIN, account, LONG_TIMEOUT, () -> {
            assertTrue(change.apply(economy(), PLUGIN, account), change + " failed inside the callback");
            return stateOf(account);
        });

        assertNotEquals(before, changed);
        assertEquals(changed, stateOf(account));
    }

    @Test
    void callbacks_that_check_the_balance_before_withdrawing_never_overdraw() throws Exception {
        var account = createFundedAccount();
        var withdrawals = new AtomicInteger();
        var callers = Stream.generate(() -> BackgroundCall.start(() -> {
            for (int i = 0; i < 25; i++) {
                if (withdrawIfCovered(account)) withdrawals.incrementAndGet();
            }
            return null;
        })).limit(8).toList();

        for (var caller : callers) {
            caller.result();
        }

        assertEquals(10, withdrawals.get());
        assertEquals("0", stateOf(account).balance());
    }

    private boolean withdrawIfCovered(UUID account) {
        return lock(account, LONG_TIMEOUT, () -> {
            var covered = economy().has(PLUGIN, account, BigDecimal.TEN);
            Thread.yield();
            return covered && economy().withdraw(PLUGIN, account, BigDecimal.TEN).transactionSuccess();
        });
    }

    @Test
    void callbacks_that_change_each_others_accounts_both_complete() throws Exception {
        var account = createFundedAccount();
        var other = createFundedAccount();
        var bothRunning = new CountDownLatch(2);

        var first = lockThenDeposit(account, other, bothRunning);
        var second = lockThenDeposit(other, account, bothRunning);

        assertEquals(first.result() ? "110" : "100", stateOf(other).balance());
        assertEquals(second.result() ? "110" : "100", stateOf(account).balance());
        assertLockIsFree(account);
        assertLockIsFree(other);
    }

    private BackgroundCall<Boolean> lockThenDeposit(UUID account, UUID other, CountDownLatch bothRunning) {
        return lockInBackground(account, () -> {
            meet(bothRunning);
            return economy().deposit(PLUGIN, other, BigDecimal.TEN).transactionSuccess();
        });
    }

    @ParameterizedTest
    @EnumSource
    void a_legacy_change_from_another_thread_waits_until_the_callback_completes(LegacyAccountChange change)
            throws Exception {
        var legacy = requireLegacyEconomy();
        var player = playerFor(change);
        var before = LegacyAccountState.of(legacy, player);

        var waiting = economy().withAccountLock(PLUGIN, player.getUniqueId(), LONG_TIMEOUT, () -> {
            var changing = BackgroundCall.start(() -> change.apply(legacy, player));
            changing.assertWaits("Legacy " + change);
            assertEquals(before, LegacyAccountState.of(legacy, player));
            return changing;
        });

        assertTrue(waiting.result(), "Legacy " + change + " failed after the callback completed");
        assertNotEquals(before, LegacyAccountState.of(legacy, player));
    }

    @ParameterizedTest
    @EnumSource
    void a_callback_changes_the_account_it_locks_through_the_legacy_api(LegacyAccountChange change)
            throws Exception {
        var legacy = requireLegacyEconomy();
        var player = playerFor(change);
        var before = LegacyAccountState.of(legacy, player);

        var changed = economy().withAccountLock(PLUGIN, player.getUniqueId(), LONG_TIMEOUT, () -> {
            assertTrue(change.apply(legacy, player), "Legacy " + change + " failed inside the callback");
            return LegacyAccountState.of(legacy, player);
        });

        assertNotEquals(before, changed);
        assertEquals(changed, LegacyAccountState.of(legacy, player));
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

    private UUID accountFor(AccountChange change) {
        return change == AccountChange.CREATE ? UUID.randomUUID() : createFundedAccount();
    }

    private net.milkbowl.vault.economy.Economy requireLegacyEconomy() {
        var legacy = legacyEconomy();
        assumeTrue(legacy.isPresent(), "The provider has no legacy economy");
        return legacy.get();
    }

    private OfflinePlayer playerFor(LegacyAccountChange change) {
        var account = change == LegacyAccountChange.CREATE ? UUID.randomUUID() : createFundedAccount();
        return TestPlayer.withAccount(account, nameFor(account));
    }

    private UUID createFundedAccount() {
        var account = createAccount();
        assertTrue(economy().set(PLUGIN, account, new BigDecimal(100)).transactionSuccess(),
                "The test's account wasn't funded");
        return account;
    }

    private AccountState stateOf(UUID account) {
        return AccountState.of(economy(), PLUGIN, account);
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
