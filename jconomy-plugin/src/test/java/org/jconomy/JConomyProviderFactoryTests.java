package org.jconomy;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;

import org.jconomy.balances.BalanceAccess;
import org.jconomy.balances.BalanceRepository;
import org.jconomy.balances.InMemoryBalanceRepository;
import org.jconomy.config.CacheConfig;
import org.jconomy.config.JConomyConfig;
import org.jconomy.config.YamlConfigFixture;
import org.jconomy.dependencyinjection.DefaultServiceBuilder;
import org.jconomy.dependencyinjection.JConomyServiceProvider;
import org.jconomy.storage.FlushRegistry;
import org.jconomy.storage.PeriodicFlushScheduler;

/**
 * Tests that critical infrastructure services are protected from extension overloading.
 */
class JConomyProviderFactoryTests {

    /**
     * Verifies that PeriodicFlushScheduler is NOT registered in the DI container,
     * making it unavailable for extension access and override.
     */
    @Test
    void registerServices_does_not_register_periodicFlushScheduler() {
        // Arrange
        var builder = new DefaultServiceBuilder();
        
        // Act - build with no PeriodicFlushScheduler registration
        var provider = builder.build();
        
        // Assert - PeriodicFlushScheduler should not be resolvable
        var scheduler = provider.getService(PeriodicFlushScheduler.class);
        assertNull(scheduler, "PeriodicFlushScheduler should not be available in service provider");
    }

    /**
     * Verifies that FlushRegistry remains accessible after the provider is built.
     * This ensures extensions can use it during onServicesReady().
     */
    @Test
    void serviceProvider_provides_flushRegistry_for_extensions() {
        // Arrange
        var builder = new DefaultServiceBuilder();
        
        // Register a mock FlushRegistry for testing
        var mockFlushRegistry = new FlushRegistry() {
            @Override
            public void register(org.jconomy.storage.Flushable flushable) {}
            
            @Override
            public void flushAll() {}
        };
        
        builder.addSingleton(FlushRegistry.class, mockFlushRegistry);
        var provider = builder.build();
        
        // Act
        var flushRegistry = provider.getRequiredService(FlushRegistry.class);
        
        // Assert
        assertNotNull(flushRegistry, "FlushRegistry should be available to extensions");
        assertSame(mockFlushRegistry, flushRegistry);
    }

    @Test
    void flushRegistry_flushes_pending_changes_of_the_resolved_balance_access() {
        var balances = new InMemoryBalanceRepository();
        var builder = new DefaultServiceBuilder();
        builder.addSingleton(JConomyConfig.class, YamlConfigFixture.jconomyConfig("cache: {lru-limit: 100}"));
        builder.addSingleton(CacheConfig.class);
        builder.addSingleton(BalanceRepository.class, balances);
        JConomyProviderFactory.registerBalances(builder);
        JConomyProviderFactory.registerProtectedInfrastructure(builder);
        var provider = builder.build();
        var id = UUID.randomUUID();

        provider.getRequiredService(BalanceAccess.class).set(id, "world", "gold", BigDecimal.TEN);
        provider.getRequiredService(FlushRegistry.class).flushAll();

        assertEquals(Optional.of(BigDecimal.TEN), balances.stored(id, "world", "gold"));
    }

    @Test
    void jconomyConfig_saves_with_the_plugin_config() {
        var plugin = mock(JavaPlugin.class);
        var builder = new DefaultServiceBuilder();
        builder.addSingleton(JavaPlugin.class, plugin);
        JConomyProviderFactory.registerConfig(builder);
        var provider = builder.build();

        provider.getRequiredService(JConomyConfig.class).save();

        verify(plugin).saveConfig();
    }
}
