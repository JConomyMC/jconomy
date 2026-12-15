package org.jconomy.commands.admin;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.execution.CommandExecutionHandler;
import org.junit.jupiter.api.Test;

import org.jconomy.commands.CommandManagerFixture;

class BalanceCommandRegistrarTests {

    @Test
    @SuppressWarnings("unchecked")
    void register_routes_each_balance_command_to_its_handler() {
        var commandManager = new CommandManagerFixture();
        CommandExecutionHandler<CommandSender> getHandler = mock(CommandExecutionHandler.class);
        CommandExecutionHandler<CommandSender> setHandler = mock(CommandExecutionHandler.class);
        CommandExecutionHandler<CommandSender> addHandler = mock(CommandExecutionHandler.class);
        CommandExecutionHandler<CommandSender> removeHandler = mock(CommandExecutionHandler.class);

        new BalanceCommandRegistrar(commandManager, getHandler, setHandler, addHandler, removeHandler).register();

        assertSame(getHandler, commandManager.command("jconomy balance get").commandExecutionHandler());
        assertSame(setHandler, commandManager.command("jconomy balance set").commandExecutionHandler());
        assertSame(addHandler, commandManager.command("jconomy balance add").commandExecutionHandler());
        assertSame(removeHandler, commandManager.command("jconomy balance remove").commandExecutionHandler());
    }
}
