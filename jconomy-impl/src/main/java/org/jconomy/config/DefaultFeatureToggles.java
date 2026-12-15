package org.jconomy.config;

import org.jconomy.FeatureToggles;

public class DefaultFeatureToggles implements FeatureToggles {
    private final JConomyConfig config;

    public DefaultFeatureToggles(JConomyConfig config) {
        this.config = config;
    }

    @Override
    public boolean isEnabled(String featureName) {
        return config.getSection("features").getSection(featureName).getBoolean("enabled", false);
    }
}