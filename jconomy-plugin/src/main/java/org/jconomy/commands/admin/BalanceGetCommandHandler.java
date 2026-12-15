package org.jconomy.commands.admin;

import java.math.BigDecimal;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.execution.CommandExecutionHandler;

import org.jconomy.balances.BalanceAccess;
import org.jconomy.config.economy.EconomyConfig;

public class BalanceGetCommandHandler implements CommandExecutionHandler<CommandSender> {

    private final BalanceAccess balanceAccess;
    private final EconomyConfig economyConfig;
    private final AdminArgumentParser argumentParser;

    public BalanceGetCommandHandler(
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

        var player = argumentParser.resolvePlayer(sender, playerName);
        if (player == null) return;

        if (!argumentParser.validateCurrency(sender, currency)) return;

        var world = economyConfig.getDefaultWorldName();
        var balance = balanceAccess.get(player.getUniqueId(), world, currency)
                .orElse(BigDecimal.ZERO);

        sender.sendMessage(playerName + "'s " + currency + " balance: " + balance.toPlainString());
    }
}
