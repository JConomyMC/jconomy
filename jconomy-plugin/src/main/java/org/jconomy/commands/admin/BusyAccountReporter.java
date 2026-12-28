package org.jconomy.commands.admin;

import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.command.CommandSender;

import org.jconomy.accounts.AccountBusyException;

public class BusyAccountReporter {

    private final Logger logger;

    public BusyAccountReporter(Logger logger) {
        this.logger = logger;
    }

    public void report(CommandSender sender, String playerName, AccountBusyException ex) {
        logger.log(Level.WARNING, String.format("%s ran a command on the account of %s but it failed",
                sender.getName(), playerName), ex);
        sender.sendMessage("The account for " + playerName + " is busy. Try again later.");
    }
}
