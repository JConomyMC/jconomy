package org.jconomy.config;

import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;

public class DefaultJConomyConfig implements JConomyConfig {

    private final Supplier<ConfigurationSection> configurationSectionSupplier;
    private final BiConsumer<String, Object> writer;
    private final Runnable saveAction;

    public DefaultJConomyConfig(Supplier<ConfigurationSection> configurationSectionSupplier, Runnable saveAction) {
        this.configurationSectionSupplier = configurationSectionSupplier;
        this.writer = (path, value) -> getConfigurationSection().set(path, value);
        this.saveAction = saveAction;
    }

    private DefaultJConomyConfig(
            Supplier<ConfigurationSection> configurationSectionSupplier,
            BiConsumer<String, Object> writer,
            Runnable saveAction) {
        this.configurationSectionSupplier = configurationSectionSupplier;
        this.writer = writer;
        this.saveAction = saveAction;
    }

    private ConfigurationSection getConfigurationSection() {
        return configurationSectionSupplier.get();
    }

    @Override
    public boolean getBoolean(String path) {
        return getConfigurationSection().getBoolean(path);
    }

    @Override
    public boolean getBoolean(String path, boolean def) {
        return getConfigurationSection().getBoolean(path, def);
    }

    @Override
    public List<Boolean> getBooleanList(String path) {
        return getConfigurationSection().getBooleanList(path);
    }

    @Override
    public double getDouble(String path) {
        return getConfigurationSection().getDouble(path);
    }

    @Override
    public double getDouble(String path, double def) {
        return getConfigurationSection().getDouble(path, def);
    }

    @Override
    public List<Double> getDoubleList(String path) {
        return getConfigurationSection().getDoubleList(path);
    }

    @Override
    public int getInt(String path) {
        return getConfigurationSection().getInt(path);
    }

    @Override
    public int getInt(String path, int def) {
        return getConfigurationSection().getInt(path, def);
    }

    @Override
    public List<Integer> getIntegerList(String path) {
        return getConfigurationSection().getIntegerList(path);
    }

    @Override
    public String getString(String path) {
        return getConfigurationSection().getString(path);
    }

    @Override
    public String getString(String path, String def) {
        return getConfigurationSection().getString(path, def);
    }

    @Override
    public List<String> getStringList(String path) {
        return getConfigurationSection().getStringList(path);
    }

    @Override
    public boolean contains(String path) {
        return getConfigurationSection().contains(path);
    }

    @Override
    public boolean isSet(String path) {
        return getConfigurationSection().isSet(path);
    }

    @Override
    public Set<String> getKeys(boolean deep) {
        return getConfigurationSection().getKeys(deep);
    }

    @Override
    public void set(String path, Object value) {
        writer.accept(path, value);
    }

    @Override
    public JConomyConfig getSection(String path) {
        var section = getConfigurationSection();
        return new DefaultJConomyConfig(() -> {
            var child = section.getConfigurationSection(path);
            return child != null ? child : new MemoryConfiguration();
        }, (childPath, value) -> set(path + "." + childPath, value), saveAction);
    }

    @Override
    public void save() {
        saveAction.run();
    }

}