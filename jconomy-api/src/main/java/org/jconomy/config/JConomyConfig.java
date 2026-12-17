package org.jconomy.config;

import java.util.List;
import java.util.Set;

public interface JConomyConfig {
    boolean getBoolean(String path);

    boolean getBoolean(String path, boolean def);

    List<Boolean> getBooleanList(String path);

    double getDouble(String path);

    double getDouble(String path, double def);

    List<Double> getDoubleList(String path);

    int getInt(String path);

    int getInt(String path, int def);

    List<Integer> getIntegerList(String path);

    String getString(String path);

    String getString(String path, String def);

    List<String> getStringList(String path);

    boolean contains(String path);

    boolean isSet(String path);

    Set<String> getKeys(boolean deep);
    
    JConomyConfig getSection(String path);

    /**
     * Sets the value at {@code path}, replacing any existing value.
     * <p>
     * The change is visible to every reader of the configuration at once. It is
     * not written to {@code config.yml} until the configuration is saved.
     * </p>
     *
     * @param path  the path of the value to set
     * @param value the new value, or {@code null} to remove the value
     */
    void set(String path, Object value);

    /**
     * Writes the whole configuration, including values set through any section,
     * to {@code config.yml}.
     */
    void save();
}
