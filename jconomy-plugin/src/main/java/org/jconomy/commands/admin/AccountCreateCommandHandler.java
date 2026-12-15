package org.jconomy.commands.admin;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.execution.CommandExecutionHandler;

import org.jconomy.accounts.Account;
import org.jconomy.accounts.CachedAccountRepository;

public class AccountCreateCommandHandler implements CommandExecutionHandler<CommandSender> {

    private final CachedAccountRepository accountAccess;
    private final AdminArgumentParser argumentParser;

    public AccountCreateCommandHandler(CachedAccountRepository accountAccess, AdminArgumentParser argumentParser) {
        this.accountAccess = accountAccess;
        this.argumentParser = argumentParser;
    }

    public void execute(CommandContext<CommandSender> context) {
        var sender = context.sender();
        String playerName = context.get("player");

        var player = argumentParser.resolvePlayer(sender, playerName);
        if (player == null) return;

        var id = player.getUniqueId();
        var created = accountAccess.getAccount(id).isEmpty();
        if (created) accountAccess.save(new Account(id, player.getName()));
        if (created) {
            sender.sendMessage("Created account for " + playerName);
        } else {
            sender.sendMessage("Account already exists for " + playerName);
        }
    }
}
