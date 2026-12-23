package org.jconomy.accounts;

import java.util.UUID;

public class AccountBusyException extends RuntimeException {

    public AccountBusyException(UUID accountId, Throwable cause) {
        super(String.format("Account(accountId='%s') is busy", accountId), cause);
    }
}
