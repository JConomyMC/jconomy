package org.jconomy.vault;

import org.bukkit.OfflinePlayer;

import net.milkbowl.vault.economy.Economy;

/** Every operation of the legacy API that changes a player's account. */
enum LegacyAccountChange {

    DEPOSIT {
        @Override
        boolean apply(Economy economy, OfflinePlayer player) {
            return economy.depositPlayer(player, 10).transactionSuccess();
        }
    },
    WITHDRAW {
        @Override
        boolean apply(Economy economy, OfflinePlayer player) {
            return economy.withdrawPlayer(player, 10).transactionSuccess();
        }
    },
    CREATE {
        @Override
        boolean apply(Economy economy, OfflinePlayer player) {
            return economy.createPlayerAccount(player);
        }
    };

    /** Makes the change, and returns whether the economy reported success. */
    abstract boolean apply(Economy economy, OfflinePlayer player);
}
