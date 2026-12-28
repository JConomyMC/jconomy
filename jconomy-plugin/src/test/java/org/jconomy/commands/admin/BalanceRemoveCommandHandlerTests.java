package org.jconomy.commands.admin;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.logging.Logger;

import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.context.CommandContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.jconomy.accounts.AccountLocks;
import org.jconomy.accounts.LockedAccount;
import org.jconomy.balances.BalanceAccess;
import org.jconomy.adapters.PlayerResolver;
import org.jconomy.config.YamlConfigFixture;
import org.jconomy.config.economy.EconomyConfig;

class BalanceRemoveCommandHandlerTests {

    private BalanceAccess balanceAccess;
    private EconomyConfig economyConfig;
    private PlayerResolver playerResolver;
    private CommandSender sender;
    private CommandContext<CommandSender> context;
    private AccountLocks accountLocks;
    private BalanceRemoveCommandHandler handler;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        balanceAccess = mock(BalanceAccess.class);
        economyConfig = YamlConfigFixture.economyConfig("""
                default-world: world
                currencies:
                  gold:
                    display-name-singular: Gold
                """);
        playerResolver = mock(PlayerResolver.class);
        sender = mock(CommandSender.class);
        context = mock(CommandContext.class);
        when(context.sender()).thenReturn(sender);
        accountLocks = new AccountLocks(Duration.ofMillis(10));
        handler = new BalanceRemoveCommandHandler(balanceAccess, economyConfig, new AdminArgumentParser(playerResolver, economyConfig),
                accountLocks, new BusyAccountReporter(Logger.getAnonymousLogger()));
    }

    @Test
    void execute_subtracts_from_existing_balance_and_confirms_to_sender() {
        var playerId = UUID.randomUUID();
        var player = mock(OfflinePlayer.class);
        when(player.getUniqueId()).thenReturn(playerId);
        when(playerResolver.resolve("Steve")).thenReturn(player);
        when(context.get("player")).thenReturn("Steve");
        when(context.get("currency")).thenReturn("gold");
        when(context.get("amount")).thenReturn("30");
        when(balanceAccess.adjust(playerId, "world", "gold", new BigDecimal("-30"))).thenReturn(BigDecimal.valueOf(70));

        handler.execute(context);

        verify(balanceAccess).adjust(playerId, "world", "gold", new BigDecimal("-30"));
        verify(sender).sendMessage(contains("70"));
    }

    @Test
    void execute_sends_error_when_player_unknown() {
        when(context.get("player")).thenReturn("Ghost");
        when(context.get("currency")).thenReturn("gold");
        when(context.get("amount")).thenReturn("30");
        when(playerResolver.resolve("Ghost")).thenThrow(new NoSuchElementException());

        handler.execute(context);

        verify(sender).sendMessage(anyString());
        verify(balanceAccess, never()).adjust(any(), any(), any(), any());
    }

    @Test
    void execute_sends_error_when_currency_unknown() {
        var player = mock(OfflinePlayer.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(playerResolver.resolve("Steve")).thenReturn(player);
        when(context.get("player")).thenReturn("Steve");
        when(context.get("currency")).thenReturn("diamonds");
        when(context.get("amount")).thenReturn("30");

        handler.execute(context);

        verify(sender).sendMessage(anyString());
        verify(balanceAccess, never()).adjust(any(), any(), any(), any());
    }

    @Test
    void execute_sends_error_when_amount_is_invalid() {
        var player = mock(OfflinePlayer.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(playerResolver.resolve("Steve")).thenReturn(player);
        when(context.get("player")).thenReturn("Steve");
        when(context.get("currency")).thenReturn("gold");
        when(context.get("amount")).thenReturn("notanumber");

        handler.execute(context);

        verify(sender).sendMessage(anyString());
        verify(balanceAccess, never()).adjust(any(), any(), any(), any());
    }

    @Test
    void execute_tells_sender_when_account_is_busy() {
        var playerId = UUID.randomUUID();
        var player = mock(OfflinePlayer.class);
        when(player.getUniqueId()).thenReturn(playerId);
        when(playerResolver.resolve("Steve")).thenReturn(player);
        when(context.get("player")).thenReturn("Steve");
        when(context.get("currency")).thenReturn("gold");
        when(context.get("amount")).thenReturn("50");
        try (var account = LockedAccount.lock(accountLocks, playerId)) {
            handler.execute(context);
        }

        verify(sender).sendMessage("The account for Steve is busy. Try again later.");
        verify(balanceAccess, never()).adjust(any(), any(), any(), any());
    }
}
