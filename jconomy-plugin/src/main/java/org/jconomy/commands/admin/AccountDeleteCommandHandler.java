package org.jconomy.commands.admin;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.execution.CommandExecutionHandler;

import org.jconomy.accounts.AccountDeleter;

public class AccountDeleteCommandHandler implements CommandExecutionHandler<CommandSender> {

    private final AccountDeleter accountDeleter;
    private final AdminArgumentParser argumentParser;

    public AccountDeleteCommandHandler(AccountDeleter accountDeleter, AdminArgumentParser argumentParser) {
        this.accountDeleter = accountDeleter;
        this.argumentParser = argumentParser;
    }

    public void execute(CommandContext<CommandSender> context) {
        var sender = context.sender();
        String playerName = context.get("player");

        var player = argumentParser.resolvePlayer(sender, playerName);
        if (player == null) return;

        accountDeleter.delete(player.getUniqueId());
        sender.sendMessage("Deleted account for " + playerName);
    }
}
