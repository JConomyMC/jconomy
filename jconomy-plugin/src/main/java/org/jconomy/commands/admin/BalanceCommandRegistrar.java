package org.jconomy.commands.admin;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.execution.CommandExecutionHandler;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.permission.Permission;

public class BalanceCommandRegistrar {

    private final CommandManager<CommandSender> commandManager;
    private final CommandExecutionHandler<CommandSender> getHandler;
    private final CommandExecutionHandler<CommandSender> setHandler;
    private final CommandExecutionHandler<CommandSender> addHandler;
    private final CommandExecutionHandler<CommandSender> removeHandler;

    public BalanceCommandRegistrar(
            CommandManager<CommandSender> commandManager,
            CommandExecutionHandler<CommandSender> getHandler,
            CommandExecutionHandler<CommandSender> setHandler,
            CommandExecutionHandler<CommandSender> addHandler,
            CommandExecutionHandler<CommandSender> removeHandler) {
        this.commandManager = commandManager;
        this.getHandler = getHandler;
        this.setHandler = setHandler;
        this.addHandler = addHandler;
        this.removeHandler = removeHandler;
    }

    public void register() {
        var base = commandManager.commandBuilder("jconomy").literal("balance");

        commandManager.command(base
                .literal("get")
                .required("player", StringParser.stringParser())
                .required("currency", StringParser.stringParser())
                .permission(Permission.of("jconomy.admin.balance.get"))
                .handler(getHandler));

        commandManager.command(base
                .literal("set")
                .required("player", StringParser.stringParser())
                .required("currency", StringParser.stringParser())
                .required("amount", StringParser.stringParser())
                .permission(Permission.of("jconomy.admin.balance.set"))
                .handler(setHandler));

        commandManager.command(base
                .literal("add")
                .required("player", StringParser.stringParser())
                .required("currency", StringParser.stringParser())
                .required("amount", StringParser.stringParser())
                .permission(Permission.of("jconomy.admin.balance.add"))
                .handler(addHandler));

        commandManager.command(base
                .literal("remove")
                .required("player", StringParser.stringParser())
                .required("currency", StringParser.stringParser())
                .required("amount", StringParser.stringParser())
                .permission(Permission.of("jconomy.admin.balance.remove"))
                .handler(removeHandler));
    }
}
