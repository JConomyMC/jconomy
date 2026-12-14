package org.jconomy.lifecycle;

import java.util.logging.Level;
import java.util.logging.Logger;

import org.jconomy.extensions.ExtensionLifecycle;
import org.jconomy.storage.FlushRegistry;
import org.jconomy.storage.PeriodicFlushScheduler;

public class PluginShutdown {
    private final PeriodicFlushScheduler scheduler;
    private final FlushRegistry flushRegistry;
    private final ExtensionLifecycle extensionManager;
    private final Logger logger;

    public PluginShutdown(
            PeriodicFlushScheduler scheduler, FlushRegistry flushRegistry,
            ExtensionLifecycle extensionManager, Logger logger) {
        this.scheduler = scheduler;
        this.flushRegistry = flushRegistry;
        this.extensionManager = extensionManager;
        this.logger = logger;
    }

    public void run() {
        boolean schedulerIdle = scheduler == null || stopScheduler();
        if (flushRegistry != null) {
            if (schedulerIdle) {
                runStep("Failed to flush pending changes", flushRegistry::flushAll);
            } else {
                logger.severe("Periodic flush still running after shutdown timeout; skipping final flush. "
                        + "Unflushed balance changes may be lost.");
            }
        }
        runStep("Failed to close extensions", extensionManager::close);
    }

    private boolean stopScheduler() {
        try {
            return scheduler.stopAndAwaitIdle();
        } catch (Exception ex) {
            logger.log(Level.WARNING, "Failed to stop periodic flush scheduler", ex);
            return true;
        }
    }

    private void runStep(String failureMessage, Runnable step) {
        try {
            step.run();
        } catch (Exception ex) {
            logger.log(Level.WARNING, failureMessage, ex);
        }
    }
}
