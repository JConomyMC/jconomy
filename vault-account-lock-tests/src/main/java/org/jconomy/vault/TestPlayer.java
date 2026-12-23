package org.jconomy.vault;

import java.lang.reflect.Proxy;
import java.util.UUID;

import org.bukkit.OfflinePlayer;

/**
 * Creates players that have only a unique id and a name. They are proxies because the methods of
 * {@link OfflinePlayer} differ between Bukkit versions.
 */
final class TestPlayer {

    private TestPlayer() {
    }

    static OfflinePlayer withAccount(UUID account, String name) {
        return (OfflinePlayer) Proxy.newProxyInstance(
                OfflinePlayer.class.getClassLoader(),
                new Class<?>[] {OfflinePlayer.class},
                (player, method, arguments) -> switch (method.getName()) {
                    case "getUniqueId" -> account;
                    case "getName" -> name;
                    case "hashCode" -> account.hashCode();
                    case "equals" -> player == arguments[0];
                    case "toString" -> "TestPlayer(" + account + ")";
                    default -> throw new UnsupportedOperationException(
                            "The test's player has only a unique id and a name, not " + method.getName());
                });
    }
}
