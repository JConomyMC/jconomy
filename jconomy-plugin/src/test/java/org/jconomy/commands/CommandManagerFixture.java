package org.jconomy.commands;

import java.util.stream.Collectors;

import org.bukkit.command.CommandSender;
import org.incendo.cloud.Command;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.component.CommandComponent;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.internal.CommandRegistrationHandler;

public final class CommandManagerFixture extends CommandManager<CommandSender> {

    public CommandManagerFixture() {
        super(ExecutionCoordinator.simpleCoordinator(), CommandRegistrationHandler.nullCommandRegistrationHandler());
    }

    @Override
    public boolean hasPermission(CommandSender sender, String permission) {
        return true;
    }

    public Command<CommandSender> command(String path) {
        return commands().stream()
                .filter(command -> literalPath(command).equals(path))
                .findFirst()
                .orElseThrow();
    }

    private static String literalPath(Command<CommandSender> command) {
        return command.components().stream()
                .filter(component -> component.type() == CommandComponent.ComponentType.LITERAL)
                .map(CommandComponent::name)
                .collect(Collectors.joining(" "));
    }
}
