package org.jconomy.storage;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.jconomy.config.CacheConfig;
import org.jconomy.config.YamlConfigFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PeriodicFlushSchedulerTests {

    private JavaPlugin plugin;
    private BukkitScheduler scheduler;
    private FlushRegistry registry;
    private CacheConfig.PeriodicFlushConfig periodicFlushConfig;
    private BukkitTask task;

    @BeforeEach
    void setUp() {
        plugin = mock(JavaPlugin.class);
        scheduler = mock(BukkitScheduler.class);
        registry = mock(FlushRegistry.class);
        periodicFlushConfig = periodicFlushConfig(10);
        task = mock(BukkitTask.class);

        when(scheduler.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong())).thenReturn(task);
    }

    @Test
    void start_schedules_repeating_task_with_configured_interval() {
        new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig).start();

        verify(scheduler).runTaskTimer(eq(plugin), any(Runnable.class), eq(1200L), eq(1200L));
    }

    @Test
    void timer_trigger_dispatches_async_flush_when_not_already_flushing() {
        var timerBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), timerBody.capture(), anyLong(), anyLong())).thenReturn(task);

        new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig).start();
        timerBody.getValue().run();

        verify(scheduler).runTaskAsynchronously(eq(plugin), any(Runnable.class));
    }

    @Test
    void timer_trigger_skips_async_flush_when_previous_flush_still_running() {
        var timerBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), timerBody.capture(), anyLong(), anyLong())).thenReturn(task);
        // Don't run the async body, so flushing stays true after first trigger
        when(scheduler.runTaskAsynchronously(eq(plugin), any(Runnable.class))).thenReturn(task);

        new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig).start();
        timerBody.getValue().run(); // flushing -> true, dispatches async (not yet completed)
        timerBody.getValue().run(); // flushing still true, should skip

        verify(scheduler, times(1)).runTaskAsynchronously(eq(plugin), any(Runnable.class));
    }

    @Test
    void async_flush_calls_flush_registry() {
        var timerBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), timerBody.capture(), anyLong(), anyLong())).thenReturn(task);
        var asyncBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskAsynchronously(eq(plugin), asyncBody.capture())).thenReturn(task);

        new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig).start();
        timerBody.getValue().run();
        asyncBody.getValue().run();

        verify(registry).flushAll();
    }

    @Test
    void async_flush_resets_flushing_flag_so_next_trigger_dispatches_again() {
        var timerBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), timerBody.capture(), anyLong(), anyLong())).thenReturn(task);
        // Run the async body immediately so flushing is reset before second trigger
        doAnswer(inv -> {
            inv.getArgument(1, Runnable.class).run();
            return task;
        }).when(scheduler).runTaskAsynchronously(eq(plugin), any(Runnable.class));

        new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig).start();
        timerBody.getValue().run(); // dispatches and completes async: flushing -> false
        timerBody.getValue().run(); // should dispatch again

        verify(scheduler, times(2)).runTaskAsynchronously(eq(plugin), any(Runnable.class));
    }

    @Test
    void stopAndAwaitIdle_cancels_the_scheduled_task() {
        var flushScheduler = new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig);
        flushScheduler.start();

        flushScheduler.stopAndAwaitIdle();

        verify(task).cancel();
    }

    @Test
    void stopAndAwaitIdle_before_start_returns_idle() {
        assertTrue(new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig).stopAndAwaitIdle());
    }

    @Test
    void stopAndAwaitIdle_returns_idle_when_no_flush_in_flight() {
        var flushScheduler = new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig);
        flushScheduler.start();

        assertTrue(flushScheduler.stopAndAwaitIdle());
    }

    @Test
    void timer_trigger_after_stop_does_not_dispatch_async_flush() {
        var timerBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), timerBody.capture(), anyLong(), anyLong())).thenReturn(task);
        var flushScheduler = new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig);
        flushScheduler.start();

        flushScheduler.stopAndAwaitIdle();
        timerBody.getValue().run();

        verify(scheduler, never()).runTaskAsynchronously(eq(plugin), any(Runnable.class));
    }

    @Test
    void stopAndAwaitIdle_returns_not_idle_when_flush_still_running_at_timeout() {
        periodicFlushConfig = periodicFlushConfig(0);
        var timerBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), timerBody.capture(), anyLong(), anyLong())).thenReturn(task);
        when(scheduler.runTaskAsynchronously(eq(plugin), any(Runnable.class))).thenReturn(task);
        var flushScheduler = new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig);
        flushScheduler.start();
        timerBody.getValue().run();

        assertFalse(flushScheduler.stopAndAwaitIdle());
    }

    @Test
    void stopAndAwaitIdle_waits_for_in_flight_flush_to_complete() throws Exception {
        var timerBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), timerBody.capture(), anyLong(), anyLong())).thenReturn(task);
        var asyncBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskAsynchronously(eq(plugin), asyncBody.capture())).thenReturn(task);
        var flushScheduler = new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig);
        flushScheduler.start();
        timerBody.getValue().run();

        var idle = CompletableFuture.supplyAsync(flushScheduler::stopAndAwaitIdle);
        assertFalse(idle.isDone());
        asyncBody.getValue().run();

        assertTrue(idle.get(10, TimeUnit.SECONDS));
    }

    @Test
    void stopAndAwaitIdle_reports_failure_of_in_flight_flush() {
        var failure = new IllegalStateException("simulated failure");
        doThrow(failure).when(registry).flushAll();
        var timerBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), timerBody.capture(), anyLong(), anyLong())).thenReturn(task);
        var asyncBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskAsynchronously(eq(plugin), asyncBody.capture())).thenReturn(task);
        var flushScheduler = new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig);
        flushScheduler.start();
        timerBody.getValue().run();
        assertSame(failure, assertThrows(IllegalStateException.class, asyncBody.getValue()::run));

        var thrown = assertThrows(IllegalStateException.class, flushScheduler::stopAndAwaitIdle);

        assertSame(failure, thrown.getCause());
    }

    @Test
    void timer_trigger_dispatches_again_after_failed_flush() {
        doThrow(new IllegalStateException("simulated failure")).when(registry).flushAll();
        var timerBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), timerBody.capture(), anyLong(), anyLong())).thenReturn(task);
        var asyncBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskAsynchronously(eq(plugin), asyncBody.capture())).thenReturn(task);
        new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig).start();
        timerBody.getValue().run();
        assertThrows(IllegalStateException.class, asyncBody.getValue()::run);

        timerBody.getValue().run();

        verify(scheduler, times(2)).runTaskAsynchronously(eq(plugin), any(Runnable.class));
    }

    @Test
    void stopAndAwaitIdle_reports_failure_to_dispatch_async_flush() {
        var failure = new IllegalStateException("simulated failure");
        var timerBody = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), timerBody.capture(), anyLong(), anyLong())).thenReturn(task);
        when(scheduler.runTaskAsynchronously(eq(plugin), any(Runnable.class))).thenThrow(failure);
        var flushScheduler = new PeriodicFlushScheduler(plugin, scheduler, registry, periodicFlushConfig);
        flushScheduler.start();
        assertSame(failure, assertThrows(IllegalStateException.class, timerBody.getValue()::run));

        var thrown = assertThrows(IllegalStateException.class, flushScheduler::stopAndAwaitIdle);

        assertSame(failure, thrown.getCause());
    }

    private static CacheConfig.PeriodicFlushConfig periodicFlushConfig(int shutdownTimeoutSeconds) {
        var config = YamlConfigFixture.jconomyConfig("""
                cache:
                  periodic-flush:
                    interval-ticks: 1200
                    shutdown-timeout-seconds: %d
                """.formatted(shutdownTimeoutSeconds));
        return new CacheConfig(config).getPeriodicFlushConfig();
    }
}
