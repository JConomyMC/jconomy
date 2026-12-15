package org.jconomy.commands.admin;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.execution.CommandExecutionHandler;
import org.junit.jupiter.api.Test;

import org.jconomy.commands.CommandManagerFixture;

class AccountCommandRegistrarTests {

    @Test
    @SuppressWarnings("unchecked")
    void register_routes_each_account_command_to_its_handler() {
        var commandManager = new CommandManagerFixture();
        CommandExecutionHandler<CommandSender> createHandler = mock(CommandExecutionHandler.class);
        CommandExecutionHandler<CommandSender> deleteHandler = mock(CommandExecutionHandler.class);

        new AccountCommandRegistrar(commandManager, createHandler, deleteHandler).register();

        assertSame(createHandler, commandManager.command("jconomy account create").commandExecutionHandler());
        assertSame(deleteHandler, commandManager.command("jconomy account delete").commandExecutionHandler());
    }
}
