package org.jconomy.commands.admin;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.execution.CommandExecutionHandler;

import org.jconomy.balances.BalanceAccess;
import org.jconomy.config.economy.EconomyConfig;

public class BalanceRemoveCommandHandler implements CommandExecutionHandler<CommandSender> {

    private final BalanceAccess balanceAccess;
    private final EconomyConfig economyConfig;
    private final AdminArgumentParser argumentParser;

    public BalanceRemoveCommandHandler(
            BalanceAccess balanceAccess,
            EconomyConfig economyConfig,
            AdminArgumentParser argumentParser) {
        this.balanceAccess = balanceAccess;
        this.economyConfig = economyConfig;
        this.argumentParser = argumentParser;
    }

    public void execute(CommandContext<CommandSender> context) {
        var sender = context.sender();
        String playerName = context.get("player");
        String currency = context.get("currency");
        String amountStr = context.get("amount");

        var player = argumentParser.resolvePlayer(sender, playerName);
        if (player == null) return;

        if (!argumentParser.validateCurrency(sender, currency)) return;

        var amount = argumentParser.parseAmount(sender, amountStr);
        if (amount == null) return;

        var world = economyConfig.getDefaultWorldName();
        var newAmount = balanceAccess.adjust(player.getUniqueId(), world, currency, amount.negate());

        sender.sendMessage("Removed " + amount.toPlainString() + " " + currency
                + " from " + playerName + " (new balance: " + newAmount.toPlainString() + ")");
    }
}
