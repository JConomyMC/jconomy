package org.jconomy.extensions;

import java.util.Set;
import java.util.logging.Logger;

import org.jconomy.dependencyinjection.JConomyServiceRegistrar;
import org.jconomy.dependencyinjection.JConomyServiceProvider;

public class DefaultExtensionManager implements ExtensionManager {
    private final ExtensionLoader loader;
    private final Logger logger;
    private Set<LoadedExtension> loadedExtensions = Set.of();

    public DefaultExtensionManager(ExtensionLoader loader, Logger logger) {
        this.loader = loader;
        this.logger = logger;
    }

    @Override
    public void load() {
        loadedExtensions = loader.load();
    }

    @Override
    public void configureServices(JConomyServiceRegistrar builder) {
        loadedExtensions.forEach(extension -> extension.extension().configureServices(builder));
    }

    @Override
    public void notifyServicesReady(JConomyServiceProvider provider) {
        loadedExtensions.forEach(extension -> extension.extension().onServicesReady(provider));
    }

    @Override
    public void close() {
        var classLoaderNames = new java.util.LinkedHashMap<java.net.URLClassLoader, String>();
        loadedExtensions.forEach(extension -> classLoaderNames.putIfAbsent(extension.classLoader(), extension.extension().getName()));

        classLoaderNames.forEach((classLoader, extensionName) -> {
            try {
                classLoader.close();
            } catch (Exception ex) {
                logger.warning(String.format("Failed to close classloader for extension '%s': %s", extensionName,
                        ex.getMessage()));
            }
        });
    }
}
