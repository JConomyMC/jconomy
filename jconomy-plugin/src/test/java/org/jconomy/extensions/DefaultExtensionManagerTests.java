package org.jconomy.extensions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import org.junit.jupiter.api.Test;

import org.jconomy.JConomyExtension;
import org.jconomy.dependencyinjection.JConomyServiceRegistrar;
import org.jconomy.dependencyinjection.JConomyServiceProvider;

class DefaultExtensionManagerTests {

    @Test
    void extensions_are_loaded_only_when_load_is_called() {
        var loads = new AtomicInteger();
        ExtensionLoader loader = () -> {
            loads.incrementAndGet();
            return Set.of();
        };

        var manager = new DefaultExtensionManager(loader, Logger.getLogger("test"));
        assertEquals(0, loads.get());

        manager.load();
        assertEquals(1, loads.get());
    }

    @Test
    void notifyServicesReady_calls_onServicesReady_on_each_extension() {
        var extension1 = mock(JConomyExtension.class);
        var extension2 = mock(JConomyExtension.class);
        var classLoader1 = mock(java.net.URLClassLoader.class);
        var classLoader2 = mock(java.net.URLClassLoader.class);

        ExtensionLoader loader = () -> Set.of(
                new LoadedExtension(extension1, classLoader1),
                new LoadedExtension(extension2, classLoader2));

        var manager = new DefaultExtensionManager(loader, Logger.getLogger("test"));
        manager.load();
        var provider = mock(JConomyServiceProvider.class);

        manager.notifyServicesReady(provider);

        verify(extension1).onServicesReady(provider);
        verify(extension2).onServicesReady(provider);
    }

    @Test
    void configureServices_calls_configureServices_on_each_extension() {
        var extension1 = mock(JConomyExtension.class);
        var classLoader1 = mock(java.net.URLClassLoader.class);

        ExtensionLoader loader = () -> Set.of(new LoadedExtension(extension1, classLoader1));

        var manager = new DefaultExtensionManager(loader, Logger.getLogger("test"));
        manager.load();
        var builder = mock(JConomyServiceRegistrar.class);

        manager.configureServices(builder);

        verify(extension1).configureServices(builder);
    }

    @Test
    void close_closes_each_distinct_classloader_once() throws Exception {
        var extension1 = mock(JConomyExtension.class);
        var extension2 = mock(JConomyExtension.class);
        var sharedClassLoader = mock(java.net.URLClassLoader.class);

        ExtensionLoader loader = () -> Set.of(
                new LoadedExtension(extension1, sharedClassLoader),
                new LoadedExtension(extension2, sharedClassLoader));

        var manager = new DefaultExtensionManager(loader, Logger.getLogger("test"));
        manager.load();

        manager.close();

        verify(sharedClassLoader, times(1)).close();
    }

    @Test
    void close_continues_when_classloader_close_fails() throws Exception {
        var extension1 = mock(JConomyExtension.class);
        var extension2 = mock(JConomyExtension.class);
        var failingClassLoader = mock(java.net.URLClassLoader.class);
        var healthyClassLoader = mock(java.net.URLClassLoader.class);
        var logger = mock(Logger.class);

        when(extension1.getName()).thenReturn("failing");
        doThrow(new java.io.IOException("boom")).when(failingClassLoader).close();

        ExtensionLoader loader = () -> Set.of(
                new LoadedExtension(extension1, failingClassLoader),
                new LoadedExtension(extension2, healthyClassLoader));

        var manager = new DefaultExtensionManager(loader, logger);
        manager.load();

        manager.close();

        verify(healthyClassLoader).close();
        verify(logger).warning(contains("Failed to close classloader for extension 'failing'"));
    }
}
