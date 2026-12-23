package org.jconomy.commands.admin;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.execution.CommandExecutionHandler;

import org.jconomy.accounts.Account;
import org.jconomy.accounts.AccountBusyException;
import org.jconomy.accounts.AccountLocks;
import org.jconomy.accounts.CachedAccountRepository;

public class AccountCreateCommandHandler implements CommandExecutionHandler<CommandSender> {

    private final CachedAccountRepository accountAccess;
    private final AdminArgumentParser argumentParser;
    private final AccountLocks accountLocks;
    private final BusyAccountReporter busyAccountReporter;

    public AccountCreateCommandHandler(CachedAccountRepository accountAccess, AdminArgumentParser argumentParser,
            AccountLocks accountLocks, BusyAccountReporter busyAccountReporter) {
        this.accountAccess = accountAccess;
        this.argumentParser = argumentParser;
        this.accountLocks = accountLocks;
        this.busyAccountReporter = busyAccountReporter;
    }

    public void execute(CommandContext<CommandSender> context) {
        var sender = context.sender();
        String playerName = context.get("player");

        var player = argumentParser.resolvePlayer(sender, playerName);
        if (player == null) return;

        var account = new Account(player.getUniqueId(), player.getName());
        try {
            if (accountLocks.withLock(account.getAccountId(), () -> createIfAbsent(account))) {
                sender.sendMessage("Created account for " + playerName);
            } else {
                sender.sendMessage("Account already exists for " + playerName);
            }
        } catch (AccountBusyException ex) {
            busyAccountReporter.report(sender, playerName, ex);
        }
    }

    private boolean createIfAbsent(Account account) {
        if (accountAccess.getAccount(account.getAccountId()).isPresent()) return false;
        accountAccess.save(account);
        return true;
    }
}
