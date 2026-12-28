package org.jconomy.vault;

import java.math.BigDecimal;
import java.util.UUID;

import net.milkbowl.vault2.economy.Economy;

/** Every operation of the API that changes an account. */
enum AccountChange {

    SET {
        @Override
        boolean apply(Economy economy, String pluginName, UUID account) {
            return economy.set(pluginName, account, new BigDecimal(25)).transactionSuccess();
        }
    },
    DEPOSIT {
        @Override
        boolean apply(Economy economy, String pluginName, UUID account) {
            return economy.deposit(pluginName, account, BigDecimal.TEN).transactionSuccess();
        }
    },
    WITHDRAW {
        @Override
        boolean apply(Economy economy, String pluginName, UUID account) {
            return economy.withdraw(pluginName, account, BigDecimal.TEN).transactionSuccess();
        }
    },
    CREATE {
        @Override
        boolean apply(Economy economy, String pluginName, UUID account) {
            return economy.createAccount(account, "created", true);
        }
    },
    RENAME {
        @Override
        boolean apply(Economy economy, String pluginName, UUID account) {
            return economy.renameAccount(pluginName, account, "renamed");
        }
    },
    DELETE {
        @Override
        boolean apply(Economy economy, String pluginName, UUID account) {
            return economy.deleteAccount(pluginName, account);
        }
    };

    /** Makes the change, and returns whether the economy reported success. */
    abstract boolean apply(Economy economy, String pluginName, UUID account);
}
