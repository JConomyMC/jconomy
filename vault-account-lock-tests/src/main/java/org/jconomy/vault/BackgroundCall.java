package org.jconomy.vault;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** A call running on a thread of its own. */
final class BackgroundCall<T> {

    private static final long RESULT_SECONDS = 30;

    /**
     * How long a call has to stay blocked to count as waiting. A provider that doesn't lock finishes
     * within it; one that does can't fail because of it.
     */
    private static final long BLOCKED_MILLIS = 100;

    private final FutureTask<T> task;
    private final Thread thread;

    private BackgroundCall(Callable<T> call) {
        task = new FutureTask<>(call);
        thread = new Thread(task, "account-lock-test");
        thread.setDaemon(true);
    }

    static <T> BackgroundCall<T> start(Callable<T> call) {
        var started = new BackgroundCall<>(call);
        started.thread.start();
        return started;
    }

    void assertWaits(String description) {
        try {
            while (!isBlocked() && thread.isAlive()) {
                Thread.sleep(1);
            }
            thread.join(BLOCKED_MILLIS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while checking that " + description + " waits", ex);
        }
        assertTrue(thread.isAlive(), description + " didn't wait for the account's lock");
    }

    private boolean isBlocked() {
        var state = thread.getState();
        return state == Thread.State.BLOCKED
                || state == Thread.State.WAITING
                || state == Thread.State.TIMED_WAITING;
    }

    void interrupt() {
        thread.interrupt();
    }

    boolean isDone() {
        return task.isDone();
    }

    /** Waits for the call to end, and returns its result or throws its exception. */
    T result() throws Exception {
        try {
            return task.get(RESULT_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException ex) {
            if (ex.getCause() instanceof Exception cause) throw cause;
            if (ex.getCause() instanceof Error cause) throw cause;
            throw ex;
        }
    }
}
