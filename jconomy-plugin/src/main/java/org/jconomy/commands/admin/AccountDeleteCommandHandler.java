package org.jconomy.commands.admin;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.context.CommandContext;

import org.jconomy.accounts.AccountDeleter;
import org.jconomy.commands.CommandHandler;

public class AccountDeleteCommandHandler implements CommandHandler {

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
