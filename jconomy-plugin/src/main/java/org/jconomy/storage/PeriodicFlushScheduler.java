package org.jconomy.storage;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;

import org.jconomy.config.CacheConfig;

public class PeriodicFlushScheduler {
    private final JavaPlugin plugin;
    private final BukkitScheduler scheduler;
    private final FlushRegistry registry;
    private final CacheConfig.PeriodicFlushConfig config;

    private volatile CompletableFuture<Void> inFlight = CompletableFuture.completedFuture(null);
    private volatile boolean stopped;
    private BukkitTask task;

    public PeriodicFlushScheduler(
            JavaPlugin plugin,
            BukkitScheduler scheduler,
            FlushRegistry registry,
            CacheConfig.PeriodicFlushConfig config) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.registry = registry;
        this.config = config;
    }

    public void start() {
        long interval = config.getIntervalTicks();
        task = scheduler.runTaskTimer(plugin, this::dispatchFlushIfIdle, interval, interval);
    }

    /**
     * Stops scheduling flushes and waits up to the configured shutdown timeout for a flush already in flight.
     *
     * @return {@code true} if no flush is running, {@code false} if one is still running when the wait ends
     * @throws IllegalStateException if the in-flight flush failed
     */
    public boolean stopAndAwaitIdle() {
        stopped = true;
        if (task != null) {
            task.cancel();
        }
        try {
            inFlight.get(config.getShutdownTimeout().toMillis(), TimeUnit.MILLISECONDS);
            return true;
        } catch (TimeoutException ex) {
            return false;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Periodic flush failed", ex.getCause());
        }
    }

    private void dispatchFlushIfIdle() {
        if (stopped || !inFlight.isDone()) {
            return;
        }
        var flush = new CompletableFuture<Void>();
        inFlight = flush;
        try {
            scheduler.runTaskAsynchronously(plugin, () -> flushAll(flush));
        } catch (RuntimeException ex) {
            flush.completeExceptionally(ex);
            throw ex;
        }
    }

    private void flushAll(CompletableFuture<Void> flush) {
        try {
            registry.flushAll();
            flush.complete(null);
        } catch (RuntimeException | Error ex) {
            flush.completeExceptionally(ex);
            throw ex;
        }
    }
}
