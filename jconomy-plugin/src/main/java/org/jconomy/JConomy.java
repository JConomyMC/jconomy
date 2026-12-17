package org.jconomy;

import java.util.logging.Level;

import org.apache.commons.lang.exception.ExceptionUtils;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;

import org.jconomy.commands.CommandManagerFactory;
import org.jconomy.config.migration.JConomyConfigMigrationSequence;
import org.jconomy.config.migrations.StartupConfigMigrator;
import org.jconomy.commands.admin.AccountCommandRegistrar;
import org.jconomy.commands.admin.BalanceCommandRegistrar;
import org.jconomy.commands.transfer.TransferCommandRegistrar;
import org.jconomy.commands.transfer.TransferPlanStore;
import org.jconomy.dependencyinjection.JConomyServiceProvider;
import org.jconomy.extensions.DefaultExtensionJarDiscovery;
import org.jconomy.extensions.DefaultExtensionLoader;
import org.jconomy.extensions.DefaultExtensionProviderDiscovery;
import org.jconomy.extensions.ExtensionLifecycle;
import org.jconomy.lifecycle.PluginShutdown;
import org.jconomy.listeners.PlayerJoinListener;
import org.jconomy.config.VaultLegacyAdapterConfig;
import org.jconomy.config.migrations.*;
import org.jconomy.config.CacheConfig;
import org.jconomy.accounts.AccountRepository;
import org.jconomy.balances.BalanceRepository;
import org.jconomy.storage.FlushRegistry;
import org.jconomy.storage.PeriodicFlushScheduler;
import org.jconomy.storage.StoragePreparation;
import org.jconomy.transfer.TransferExporter;
import org.jconomy.transfer.TransferImporter;

import net.milkbowl.vault2.economy.Economy;

public class JConomy extends JavaPlugin implements PluginContext {
    public static final int CONFIG_VERSION = 1;
    private final ExtensionLifecycle extensionManager = createExtensionManager();

    private JConomyServiceProvider services;
    private PeriodicFlushScheduler periodicFlushScheduler;

    private ExtensionLifecycle createExtensionManager() {
        var loader = new DefaultExtensionLoader(this, getClassLoader(),
                new DefaultExtensionJarDiscovery(this), new DefaultExtensionProviderDiscovery(this));
        return new ExtensionLifecycle(loader, getLogger());
    }

    @Override
    public void onEnable() {
        if (!isVaultUnlockedAPILoaded()) {
            getLogger().severe("VaultUnlockedAPI is not loaded. Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        try {
            saveDefaultConfig();
            extensionManager.load();
            services = JConomyProviderFactory.buildServiceProvider(this, this, extensionManager);
            // Create scheduler outside DI container to prevent extension access/override
            periodicFlushScheduler = JConomyProviderFactory.createPeriodicFlushScheduler(services);
            new StartupConfigMigrator(services.getServices(JConomyConfigMigrationSequence.class)).migrate(getConfig());
            saveConfig();
            new StoragePreparation(
                    services.getRequiredService(AccountRepository.class),
                    services.getRequiredService(BalanceRepository.class)).prepare();
                startPeriodicFlushIfEnabled();
            extensionManager.notifyServicesReady(services);
            registerServices();
            registerEvents();
            registerCommands();
        } catch (Exception ex) {
            getLogger().severe("JConomy failed to start: " + ExceptionUtils.getStackTrace(ex));
            getLogger().severe("Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    private boolean isVaultUnlockedAPILoaded() {
        try {
            Class.forName("net.milkbowl.vault2.economy.Economy");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private void startPeriodicFlushIfEnabled() {
        if (services.getRequiredService(CacheConfig.PeriodicFlushConfig.class).isEnabled()) {
            periodicFlushScheduler.start();
        }
    }

    @Override
    public void onDisable() {
        new PluginShutdown(periodicFlushScheduler, resolveFlushRegistry(), extensionManager, getLogger()).run();
    }

    private FlushRegistry resolveFlushRegistry() {
        if (services == null) {
            return null;
        }
        try {
            return services.getRequiredService(FlushRegistry.class);
        } catch (Exception ex) {
            getLogger().log(Level.WARNING, "Failed to resolve flush registry", ex);
            return null;
        }
    }


    private void registerServices() {
        getServer().getServicesManager().register(
                Economy.class,
                services.getRequiredService(Economy.class),
                this,
                ServicePriority.Normal);

        var legacyAdapterConfig = services.getRequiredService(VaultLegacyAdapterConfig.class);
        if (legacyAdapterConfig.isEnabled()) {
            getServer().getServicesManager().register(
                    net.milkbowl.vault.economy.Economy.class,
                    services.getRequiredService(net.milkbowl.vault.economy.Economy.class),
                    this,
                    ServicePriority.Normal);
        }
    }
    
    private void registerEvents() {
        var pluginManager = getServer().getPluginManager();

        pluginManager.registerEvents(services.getRequiredService(PlayerJoinListener.class), this);
    }

    private void registerCommands() {
        services.getRequiredService(BalanceCommandRegistrar.class).register();
        services.getRequiredService(AccountCommandRegistrar.class).register();

        // TODO: migrate TransferCommandRegistrar into the service provider (same pattern as
        // BalanceCommandRegistrar / AccountCommandRegistrar). Deferred — data transfer is
        // not planned for release 1.0.
        if (services.getRequiredService(FeatureToggles.class).isEnabled(FeatureNames.DATA_TRANSFER)) {
            var commandManager = new CommandManagerFactory(this).create();
            var importers = services.getServices(TransferImporter.class);
            var exporters = services.getServices(TransferExporter.class);
            new TransferCommandRegistrar(
                    commandManager,
                    importers,
                    exporters,
                    services.getRequiredService(BukkitScheduler.class),
                    this,
                    new TransferPlanStore()
            ).register();
        }
    }

}
