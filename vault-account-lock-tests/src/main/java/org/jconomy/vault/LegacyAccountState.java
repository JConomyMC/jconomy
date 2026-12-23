package org.jconomy.vault;

import org.bukkit.OfflinePlayer;

import net.milkbowl.vault.economy.Economy;

/** What the legacy API reports about a player's account. */
record LegacyAccountState(boolean exists, double balance) {

    static LegacyAccountState of(Economy economy, OfflinePlayer player) {
        return new LegacyAccountState(economy.hasAccount(player), economy.getBalance(player));
    }
}
