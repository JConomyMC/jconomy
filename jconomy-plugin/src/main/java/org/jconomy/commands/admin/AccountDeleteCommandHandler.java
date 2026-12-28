package org.jconomy.commands.admin;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.execution.CommandExecutionHandler;

import org.jconomy.accounts.AccountBusyException;
import org.jconomy.accounts.AccountDeleter;

public class AccountDeleteCommandHandler implements CommandExecutionHandler<CommandSender> {

    private final AccountDeleter accountDeleter;
    private final AdminArgumentParser argumentParser;
    private final BusyAccountReporter busyAccountReporter;

    public AccountDeleteCommandHandler(AccountDeleter accountDeleter, AdminArgumentParser argumentParser,
            BusyAccountReporter busyAccountReporter) {
        this.accountDeleter = accountDeleter;
        this.argumentParser = argumentParser;
        this.busyAccountReporter = busyAccountReporter;
    }

    public void execute(CommandContext<CommandSender> context) {
        var sender = context.sender();
        String playerName = context.get("player");

        var player = argumentParser.resolvePlayer(sender, playerName);
        if (player == null) return;

        try {
            accountDeleter.delete(player.getUniqueId());
            sender.sendMessage("Deleted account for " + playerName);
        } catch (AccountBusyException ex) {
            busyAccountReporter.report(sender, playerName, ex);
        }
    }
}
