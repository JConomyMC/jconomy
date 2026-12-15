package org.jconomy.commands.admin;

import java.math.BigDecimal;
import java.util.NoSuchElementException;

import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;

import org.jconomy.adapters.PlayerResolver;
import org.jconomy.config.economy.EconomyConfig;

public class AdminArgumentParser {

    private final PlayerResolver playerResolver;
    private final EconomyConfig economyConfig;

    public AdminArgumentParser(PlayerResolver playerResolver, EconomyConfig economyConfig) {
        this.playerResolver = playerResolver;
        this.economyConfig = economyConfig;
    }

    OfflinePlayer resolvePlayer(CommandSender sender, String playerName) {
        try {
            return playerResolver.resolve(playerName);
        } catch (NoSuchElementException e) {
            sender.sendMessage("Unknown player: " + playerName);
            return null;
        }
    }

    boolean validateCurrency(CommandSender sender, String currency) {
        if (!economyConfig.getAllCurrencyNames().contains(currency)) {
            sender.sendMessage("Unknown currency: " + currency);
            return false;
        }
        return true;
    }

    BigDecimal parseAmount(CommandSender sender, String amountStr) {
        try {
            return new BigDecimal(amountStr);
        } catch (NumberFormatException e) {
            sender.sendMessage("Invalid amount: " + amountStr);
            return null;
        }
    }
}
