package org.jconomy.commands.admin;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.execution.CommandExecutionHandler;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.permission.Permission;

public class AccountCommandRegistrar {

    private final CommandManager<CommandSender> commandManager;
    private final CommandExecutionHandler<CommandSender> createHandler;
    private final CommandExecutionHandler<CommandSender> deleteHandler;

    public AccountCommandRegistrar(
            CommandManager<CommandSender> commandManager,
            CommandExecutionHandler<CommandSender> createHandler,
            CommandExecutionHandler<CommandSender> deleteHandler) {
        this.commandManager = commandManager;
        this.createHandler = createHandler;
        this.deleteHandler = deleteHandler;
    }

    public void register() {
        var base = commandManager.commandBuilder("jconomy").literal("account");

        commandManager.command(base
                .literal("create")
                .required("player", StringParser.stringParser())
                .permission(Permission.of("jconomy.admin.account.create"))
                .handler(createHandler));

        commandManager.command(base
                .literal("delete")
                .required("player", StringParser.stringParser())
                .permission(Permission.of("jconomy.admin.account.delete"))
                .handler(deleteHandler));
    }
}
