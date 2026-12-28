package org.jconomy.vault;

import java.util.Optional;
import java.util.UUID;

import net.milkbowl.vault2.economy.Economy;

/** What the API reports about an account. The balance leaves out trailing zeros, so that equal amounts are equal. */
record AccountState(boolean exists, Optional<String> name, String balance) {

    static AccountState of(Economy economy, String pluginName, UUID account) {
        return new AccountState(
                economy.hasAccount(account),
                economy.getAccountName(account),
                economy.balance(pluginName, account).stripTrailingZeros().toPlainString());
    }
}
